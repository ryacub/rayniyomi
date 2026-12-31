package eu.kanade.presentation.entries

import android.app.Application
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import androidx.activity.ComponentDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasNoClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import aniyomi.domain.anime.SeasonAnime
import aniyomi.domain.anime.SeasonDisplayMode
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.SuccessResult
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.ConnectedPair
import eu.kanade.presentation.components.CoverCard
import eu.kanade.presentation.components.LayoutPicture
import eu.kanade.presentation.components.LayoutTile
import eu.kanade.presentation.components.LayoutTiles
import eu.kanade.presentation.components.PlainCover
import eu.kanade.presentation.components.SettingsSheetBody
import eu.kanade.presentation.components.SheetChoiceRow
import eu.kanade.presentation.components.SheetRowText
import eu.kanade.presentation.components.SheetToggleRow
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.components.SortChoiceList
import eu.kanade.presentation.components.SideOrBelowRow
import eu.kanade.presentation.components.SingleChoiceChips
import eu.kanade.presentation.components.TabbedSettingsSheetContent
import eu.kanade.presentation.components.filterTrack
import eu.kanade.presentation.entries.anime.EpisodeSettingsDialog
import eu.kanade.presentation.entries.anime.EpisodeSheetSortPage
import eu.kanade.presentation.entries.anime.SeasonSettingsDialog
import eu.kanade.presentation.entries.anime.SeasonSheetPreview
import eu.kanade.presentation.entries.components.EntryKind
import eu.kanade.presentation.entries.components.EntryOnlyForFooter
import eu.kanade.presentation.entries.components.EntrySortKind
import eu.kanade.presentation.entries.components.EntrySortPage
import eu.kanade.presentation.entries.components.RangeRows
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.chapterSortIsDefault
import eu.kanade.presentation.entries.components.chapterSortKind
import eu.kanade.presentation.entries.components.entrySheetScheme
import eu.kanade.presentation.entries.components.episodeSortIsDefault
import eu.kanade.presentation.entries.components.episodeSortKind
import eu.kanade.presentation.entries.components.seasonSortIsDefault
import eu.kanade.presentation.entries.manga.ChapterSample
import eu.kanade.presentation.entries.manga.ChapterSettingsDialog
import eu.kanade.presentation.entries.manga.ChapterSheetSortPage
import eu.kanade.presentation.entries.manga.scanlatorFilterValue
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.theme.colorscheme.CloudflareColorScheme
import eu.kanade.presentation.theme.colorscheme.CottoncandyColorScheme
import eu.kanade.presentation.theme.colorscheme.DoomColorScheme
import eu.kanade.presentation.theme.colorscheme.LavenderColorScheme
import eu.kanade.presentation.theme.colorscheme.MatrixColorScheme
import eu.kanade.presentation.theme.colorscheme.NordColorScheme
import eu.kanade.presentation.theme.colorscheme.SapphireColorScheme
import eu.kanade.presentation.theme.colorscheme.TachiyomiColorScheme
import eu.kanade.presentation.theme.colorscheme.TakoColorScheme
import eu.kanade.presentation.theme.colorscheme.TealTurqoiseColorScheme
import eu.kanade.presentation.theme.colorscheme.TidalWaveColorScheme
import eu.kanade.presentation.theme.colorscheme.YinYangColorScheme
import eu.kanade.presentation.theme.colorscheme.contrastRatio
import eu.kanade.presentation.theme.cover.CoverThemeColorUtils
import eu.kanade.tachiyomi.animesource.model.SAnime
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
import kotlinx.collections.immutable.persistentListOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.service.getChapterSort
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.items.episode.service.getEpisodeSort
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class EntrySettingsSheetPreviewTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private var previousGraph: AppGraph? = null

    private var currentPage by mutableStateOf(AllSettingsPage.FILTER)

    private val anime = Anime.create().copy(
        title = "Fixture Anime",
        // One row included, one excluded: Unseen is included, Downloaded is excluded.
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
        val basePreferences = BasePreferences(context, InMemoryPreferenceStore())
        AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
            every { this@mockk.basePreferences } returns basePreferences
            every { uiPreferences } returns UiPreferences(InMemoryPreferenceStore())
        }
    }

    @After
    fun tearDown() {
        SingletonImageLoader.reset()
        AppGraphHolder.graphOrNull = previousGraph
    }

    private fun text(res: StringResource) = context.stringResource(res)

    private fun text(res: StringResource, vararg args: Any) = context.stringResource(res, *args)

    private val seenHalf get() = text(AYMR.strings.entry_sheet_seen)
    private val readHalf get() = text(MR.strings.label_read_chapters)
    private val notDownloadedHalf get() = text(AYMR.strings.entry_sheet_not_downloaded)
    private val notBookmarkedHalf get() = text(AYMR.strings.entry_sheet_not_bookmarked)
    private val setAsDefaultWord get() = text(MR.strings.set_chapter_settings_as_default)
    private val resetWord get() = text(MR.strings.action_reset)
    private val resetToDefaultsWord get() = text(AYMR.strings.entry_sheet_reset_to_defaults)
    private val unseenRow get() = text(AYMR.strings.action_filter_unseen)
    private val unreadRow get() = text(MR.strings.action_filter_unread)
    private val downloadedRow get() = text(MR.strings.label_downloaded)
    private val bookmarkedRow get() = text(MR.strings.action_filter_bookmarked)

    private fun episode(id: Long, name: String = "Romance Dawn $id") = EpisodeList.Item(
        episode = Episode.create().copy(id = id, name = name, episodeNumber = id.toDouble()),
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
        onFontScale: (Float) -> Unit = {},
        sortIsDefault: @Composable () -> Boolean = { true },
        onResetSort: () -> Unit = {},
        setContent: (@Composable () -> Unit) -> Unit = composeRule::setContent,
    ) {
        setContent {
            onFontScale(LocalDensity.current.fontScale)
            TachiyomiPreviewTheme {
                EpisodeSettingsDialog(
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
        onDisplayGridModeChanged: (SeasonDisplayMode) -> Unit = {},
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
        onFontScale: (Float) -> Unit = {},
        instance: () -> Int = { 0 },
    ) {
        composeRule.setContent {
            onFontScale(LocalDensity.current.fontScale)
            TachiyomiPreviewTheme {
                key(instance()) {
                    SeasonSettingsDialog(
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
        shownCount: ShownCount = ShownCount(0, 0),
        scanlatorValue: String = "",
        onResetFilters: (Boolean) -> Unit = {},
        onDisplayModeChanged: (Long) -> Unit = {},
        rangeRows: RangeRows = RangeRows(),
        range: EntryNumberRange? = null,
        onRangeChanged: (EntryNumberRange?) -> Unit = {},
        onFontScale: (Float) -> Unit = {},
        firstChapter: () -> ChapterSample? = { null },
        highestChapterNumber: Double = 1.0,
        sortIsDefault: @Composable () -> Boolean = { true },
        onResetSort: () -> Unit = {},
    ) {
        composeRule.setContent {
            onFontScale(LocalDensity.current.fontScale)
            TachiyomiPreviewTheme {
                ChapterSettingsDialog(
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
        composeRule.waitForIdle()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeSheetHasNoTitleRow`() {
        setEpisodeSheet()
        composeRule.onNodeWithText(text(AYMR.strings.episode_settings)).assertDoesNotExist()
    }

    @Test
    fun `newUiSeasonSheetHasNoTitleRow`() {
        setSeasonSheet()
        composeRule.onNodeWithText(text(AYMR.strings.season_settings)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterSheetHasNoTitleRow`() {
        setChapterSheet()
        composeRule.onNodeWithText(text(MR.strings.chapter_settings)).assertDoesNotExist()
    }

    @Test
    fun `newUiEpisodeSheetSetAsDefaultActionOpensTheDialogAndConfirmSaves`() {
        var saved: Boolean? = null
        setEpisodeSheet(onSetAsDefault = { saved = it })

        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).performClick()
        composeRule.onNodeWithText(text(MR.strings.confirm_set_chapter_settings)).assertExists()
        composeRule.onNodeWithText(text(MR.strings.action_ok)).performClick()

        assertEquals(false, saved)
    }

    @Test
    fun `newUiSeasonSheetSetAsDefaultInTheFooterOpensTheDialogAndConfirmSaves`() {
        val saved = mutableListOf<Boolean>()
        setSeasonSheet(onSetAsDefault = { saved += it })

        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_only_for, "Fixture Anime")).assertExists()
        composeRule.onNodeWithText(setAsDefaultWord).performClick()
        composeRule.onNodeWithText(text(MR.strings.confirm_set_chapter_settings)).assertExists()
        composeRule.onNodeWithText(text(MR.strings.action_ok)).performClick()

        assertEquals(listOf(false), saved)
    }

    @Test
    fun `newUiChapterSheetSetAsDefaultActionOpensTheDialogAndConfirmSaves`() {
        var saved: Boolean? = null
        setChapterSheet(onSetAsDefault = { saved = it })

        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).performClick()
        composeRule.onNodeWithText(text(MR.strings.confirm_set_chapter_settings)).assertExists()
        composeRule.onNodeWithText(text(MR.strings.action_ok)).performClick()

        assertEquals(false, saved)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiFootersNameTheEntryTheSettingsApplyTo`() {
        setEpisodeSheet()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_only_for, "Fixture Anime")).assertExists()
    }

    @Test
    fun `newUiSeasonFooterNamesTheAnime`() {
        setSeasonSheet()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_only_for, "Fixture Anime")).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterFooterNamesTheManga`() {
        setChapterSheet()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_only_for, "Fixture Manga")).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterFooterResetCallsOnResetToDefault`() {
        var resets = 0
        setChapterSheet(onResetToDefault = { resets++ })

        composeRule.onNodeWithText(resetToDefaultsWord).performClick()

        assertEquals(1, resets)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeSheetOffersToResetItsFilters`() {
        setEpisodeSheet()
        composeRule.onNode(hasText(resetWord) and inPageWith(bookmarkedRow)).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonSheetHasResetOnFilterAndSortOnly`() {
        setSeasonSheet()

        composeRule.onNode(hasText(resetWord) and inPageWith(bookmarkedRow)).assertExists()
        composeRule.onNode(hasText(resetWord) and inPageWith(text(AYMR.strings.entry_sheet_sort_by))).assertExists()
        // Two in total, so the Display page has none.
        composeRule.onAllNodesWithText(resetWord).assertCountEquals(2)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiFooterStaysOnTheSortTab`() {
        setChapterSheet()

        composeRule.onNodeWithText(text(MR.strings.action_sort)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_only_for, "Fixture Manga")).assertExists()
        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertExists()
        composeRule.onNodeWithText(resetToDefaultsWord).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeFilterTabIsBadgedWithTheActiveFilterCount`() {
        setEpisodeSheet()

        composeRule.onNodeWithText("2").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeFilterTabSelectsOneHalfPerPairAndHasNoHint`() {
        setEpisodeSheet()

        half(unseenRow, unseenRow).assertIsSelected()
        half(downloadedRow, notDownloadedHalf).assertIsSelected()
        half(downloadedRow, downloadedRow).assertIsNotSelected()
        half(bookmarkedRow, bookmarkedRow).assertIsNotSelected()
        half(bookmarkedRow, notBookmarkedHalf).assertIsNotSelected()
        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonFilterTabShowsTheChosenHalves`() {
        setSeasonSheet()

        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertDoesNotExist()
        half(unseenRow, unseenRow).assertIsSelected()
        half(downloadedRow, notDownloadedHalf).assertIsSelected()
        composeRule.onAllNodes(isSelected() and inPageWith(bookmarkedRow)).assertCountEquals(2)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterFilterTabIsBadgedWithTheActiveFilterCount`() {
        setChapterSheet(scanlatorFilterActive = true)

        composeRule.onNodeWithText("3").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterFilterTabSelectsOneHalfPerPairAndHasNoHint`() {
        setChapterSheet()

        half(unreadRow, unreadRow).assertIsSelected()
        half(downloadedRow, notDownloadedHalf).assertIsSelected()
        half(downloadedRow, downloadedRow).assertIsNotSelected()
        half(bookmarkedRow, bookmarkedRow).assertIsNotSelected()
        half(bookmarkedRow, notBookmarkedHalf).assertIsNotSelected()
        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeFilterHalfSetsThatState`() {
        val changes = mutableListOf<TriState>()
        setEpisodeSheet(onUnseenFilterChanged = { changes += it })

        half(unseenRow, seenHalf).performClick()

        assertEquals(listOf(TriState.ENABLED_NOT), changes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterFilterHalfSetsThatState`() {
        val changes = mutableListOf<TriState>()
        setChapterSheet(onUnreadFilterChanged = { changes += it })

        half(unreadRow, readHalf).performClick()

        assertEquals(listOf(TriState.ENABLED_NOT), changes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeSortTabShowsFourRowsAndOneOrderText`() {
        setEpisodeSheet()
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        val names = listOf(
            text(AYMR.strings.show_episode_number),
            text(AYMR.strings.entry_sheet_sort_upload_date),
            text(AYMR.strings.entry_sheet_sort_source),
            text(AYMR.strings.entry_sheet_sort_name),
        )
        names.forEach { word(sortBy, it).assertExists() }
        val tops = names.map { word(sortBy, it).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
        composeRule.onNodeWithText("Order").assertDoesNotExist()
        word(sortBy, text(AYMR.strings.entry_sheet_first_to_last)).assertExists()
        word(sortBy, text(AYMR.strings.entry_sheet_last_to_first)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterSortTabShowsFourRowsAndOneOrderText`() {
        setChapterSheet()
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        val names = listOf(
            text(MR.strings.show_chapter_number),
            text(AYMR.strings.entry_sheet_sort_upload_date),
            text(AYMR.strings.entry_sheet_sort_source),
            text(AYMR.strings.entry_sheet_sort_name),
        )
        names.forEach { word(sortBy, it).assertExists() }
        val tops = names.map { word(sortBy, it).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
        composeRule.onNodeWithText("Order").assertDoesNotExist()
        word(sortBy, text(AYMR.strings.entry_sheet_first_to_last)).assertExists()
        word(sortBy, text(AYMR.strings.entry_sheet_last_to_first)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiScanlatorRowShowsItsValueAndNoSwitch`() {
        val value = context.pluralStringResource(AYMR.plurals.entry_sheet_scanlators_hidden, 2, 2)
        setChapterSheet(scanlatorFilterActive = true, scanlatorValue = value)

        composeRule.onNodeWithText(text(MR.strings.scanlator)).assertExists()
        composeRule.onNodeWithText(value).assertExists()
        composeRule.onNode(hasContentDescription(text(MR.strings.scanlator))).assertDoesNotExist()
    }

    @Test
    fun `scanlatorValueIsAllWhenNothingIsHidden`() {
        composeRule.setContent {
            Column {
                Text(scanlatorFilterValue(available = setOf("A", "B"), excluded = setOf("C")))
                Text(scanlatorFilterValue(available = setOf("A", "B"), excluded = setOf("A", "C")))
            }
        }

        composeRule.onNodeWithText(text(MR.strings.all)).assertExists()
        composeRule.onNodeWithText(
            context.pluralStringResource(AYMR.plurals.entry_sheet_scanlators_hidden, 1, 1),
        ).assertExists()
    }

    private fun openTab(res: StringResource) {
        currentPage = when (res) {
            MR.strings.action_filter -> AllSettingsPage.FILTER
            MR.strings.action_sort -> AllSettingsPage.SORT
            else -> AllSettingsPage.DISPLAY
        }
        composeRule.waitForIdle()
    }

    private fun top(textValue: String) = composeRule.onNodeWithText(textValue).getUnclippedBoundsInRoot().top

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeHeaderCountsTheVisibleEpisodes`() {
        val episodes = listOf(episode(1), episode(2), episode(3))
        setEpisodeSheet(episodes = episodes, visibleEpisodes = { episodes.take(1) })

        composeRule.onNodeWithText("of 3 episodes").assert(hasText("1"))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterHeaderCountsTheShownChapters`() {
        setChapterSheet(shownCount = ShownCount(shown = 1, total = 3))

        composeRule.onNodeWithText("of 3 chapters").assert(hasText("1"))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeSheetWithNoVisibleEpisodeHidesTheSampleRow`() {
        setEpisodeSheet(episodes = listOf(episode(1)), visibleEpisodes = { emptyList() })

        composeRule.onNodeWithText("None is unseen and not downloaded").assert(hasText("0"))
        openTab(MR.strings.action_display)
        composeRule.onNodeWithText("Romance Dawn 1").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeSampleRowFollowsTheNameMode`() {
        var shown by mutableStateOf(anime)
        setEpisodeSheet(anime = { shown }, episodes = listOf(episode(1)))
        openTab(MR.strings.action_display)
        val number = text(AYMR.strings.display_mode_episode, "1")
        val displayPage = text(AYMR.strings.entry_sheet_name_episodes_by)
        fun topFirst(value: String) = composeRule.onNode(
            hasText(value) and inPageWith(displayPage) and
                SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected),
        ).getUnclippedBoundsInRoot().top

        assertTrue("name mode puts the name first", topFirst("Romance Dawn 1") < topFirst(number))

        shown = anime.copy(episodeFlags = Anime.EPISODE_DISPLAY_NUMBER)
        composeRule.waitForIdle()

        assertTrue("number mode puts the number first", topFirst(number) < topFirst("Romance Dawn 1"))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeSampleRowHidesAMissingNumberInNameMode`() {
        val special = episode(1, name = "Special")
        val unnumbered = special.copy(episode = special.episode.copy(episodeNumber = -1.0))
        setEpisodeSheet(episodes = listOf(unnumbered))
        openTab(MR.strings.action_display)
        val displayPage = text(AYMR.strings.entry_sheet_name_episodes_by)

        composeRule.onNode(
            hasText("Special") and inPageWith(displayPage) and
                SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected),
        ).assertExists()
        composeRule.onNode(hasText(text(AYMR.strings.display_mode_episode, "-1")) and inPageWith(displayPage))
            .assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeDisplaySwitchesSendTheFlagsOfTheOldCheckboxes`() {
        val previews = mutableListOf<Long>()
        val summaries = mutableListOf<Long>()
        setEpisodeSheet(onShowPreviewsEnabled = { previews += it }, onShowSummariesEnabled = { summaries += it })
        openTab(MR.strings.action_display)

        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_thumbnails)).performClick()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_summaries)).performClick()

        assertEquals(listOf(Anime.EPISODE_SHOW_NOT_PREVIEWS), previews)
        assertEquals(listOf(Anime.EPISODE_SHOW_NOT_SUMMARIES), summaries)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeChosenSortRowSendsItsModeInBothDirections`() {
        val modes = mutableListOf<Long>()
        setEpisodeSheet(onSortModeChanged = { modes += it })
        openTab(MR.strings.action_sort)
        val source = word(text(AYMR.strings.entry_sheet_sort_by), text(AYMR.strings.entry_sheet_sort_source))

        source.performClick()
        composeRule.waitForIdle()
        source.performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(Anime.EPISODE_SORTING_SOURCE, Anime.EPISODE_SORTING_SOURCE), modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterChosenSortRowSendsItsModeInBothDirections`() {
        val modes = mutableListOf<Long>()
        setChapterSheet(onSortModeChanged = { modes += it })
        openTab(MR.strings.action_sort)
        val source = word(text(AYMR.strings.entry_sheet_sort_by), text(AYMR.strings.entry_sheet_sort_source))

        source.performClick()
        composeRule.waitForIdle()
        source.performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(Manga.CHAPTER_SORTING_SOURCE, Manga.CHAPTER_SORTING_SOURCE), modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeSortRowSendsItsModeAlsoWhenChosen`() {
        val modes = mutableListOf<Long>()
        setEpisodeSheet(onSortModeChanged = { modes += it })
        openTab(MR.strings.action_sort)

        word("Sort by", "Source order").performClick()
        word("Sort by", "Name").performClick()

        assertEquals(listOf(Anime.EPISODE_SORTING_SOURCE, Anime.EPISODE_SORTING_ALPHABET), modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterSortRowSendsItsModeAlsoWhenChosen`() {
        val modes = mutableListOf<Long>()
        setChapterSheet(onSortModeChanged = { modes += it })
        openTab(MR.strings.action_sort)

        word("Sort by", "Source order").performClick()
        word("Sort by", "Name").performClick()

        assertEquals(listOf(Manga.CHAPTER_SORTING_SOURCE, Manga.CHAPTER_SORTING_ALPHABET), modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeThumbnailsRowIsASwitch`() {
        setEpisodeSheet()
        openTab(MR.strings.action_display)

        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_thumbnails))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
    }

    private fun setDownloadedOnly(value: Boolean) {
        AppGraphHolder.graph.basePreferences.downloadedOnly().set(value)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeBadgeCountsTheLockedDownloadedRow`() {
        setDownloadedOnly(true)
        setEpisodeSheet(anime = { anime.copy(episodeFlags = Anime.EPISODE_SHOW_UNSEEN) })

        composeRule.onNodeWithText("2").assertExists()
        half(downloadedRow, downloadedRow).assertIsSelected().assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterBadgeCountsTheLockedDownloadedRow`() {
        setDownloadedOnly(true)
        setChapterSheet(manga = { manga.copy(chapterFlags = Manga.CHAPTER_SHOW_UNREAD) })

        composeRule.onNodeWithText("2").assertExists()
        half(downloadedRow, downloadedRow).assertIsSelected().assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeResetPassesTheDownloadedOnlySetting`() {
        setDownloadedOnly(true)
        val resets = mutableListOf<Boolean>()
        setEpisodeSheet(onResetFilters = { resets += it })

        composeRule.onNode(hasText(resetWord) and inPageWith(bookmarkedRow)).performClick()

        assertEquals(listOf(true), resets)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterResetPassesTheDownloadedOnlySetting`() {
        val resets = mutableListOf<Boolean>()
        setChapterSheet(onResetFilters = { resets += it })

        composeRule.onNode(hasText(resetWord) and inPageWith(bookmarkedRow)).performClick()

        assertEquals(listOf(false), resets)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiLongTitleKeepsSetAsDefaultVisible`() {
        val title = "A long title ".repeat(10)
        setEpisodeSheet(anime = { anime.copy(title = title) })

        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_only_for, title)).assertIsDisplayed()
        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertIsDisplayed()
    }

    @Test
    fun `newUiOffKeepsTheOverflowMenuAndHasNoChip`() {
        var resets = 0
        setChapterSheet(newUi = false, onResetToDefault = { resets++ })

        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertDoesNotExist()
        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertDoesNotExist()
        composeRule.onNodeWithText("Applies to Fixture Manga only").assertDoesNotExist()

        composeRule.onNodeWithContentDescription(text(MR.strings.label_more)).performClick()
        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertExists()
        composeRule.onNodeWithText(text(MR.strings.action_reset)).performClick()

        assertEquals(1, resets)
    }

    @Test
    fun `newUiOffEpisodeSheetKeepsTheOverflowMenu`() {
        setEpisodeSheet(newUi = false)

        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(MR.strings.label_more)).performClick()
        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertExists()
    }

    @Test
    fun `newUiOffSeasonSheetKeepsTheOverflowMenu`() {
        setSeasonSheet(newUi = false)

        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(MR.strings.label_more)).performClick()
        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertExists()
    }

    private fun setNamePair(widthDp: Int, fontScale: Float, second: () -> String) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    Box(Modifier.width(widthDp.dp)) {
                        ConnectedPair("Anzeige", "Titel", second(), firstSelected = true, onSelect = {})
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private data class TestBounds(val left: Dp, val top: Dp, val right: Dp, val bottom: Dp) {
        val width: Dp get() = right - left
        val height: Dp get() = bottom - top
    }

    private fun boundsDp(matcher: SemanticsMatcher): TestBounds {
        val bounds = composeRule.onNode(matcher).fetchSemanticsNode().boundsInRoot
        return with(composeRule.density) {
            TestBounds(bounds.left.toDp(), bounds.top.toDp(), bounds.right.toDp(), bounds.bottom.toDp())
        }
    }

    private fun isSelectableGroup() = SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)

    private fun hasRadioRole() = SemanticsMatcher("hasRadioRole") { node ->
        node.config.contains(SemanticsProperties.Role) &&
            node.config[SemanticsProperties.Role] == Role.RadioButton
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `germanNamePairsStackAtLargeText`() {
        val secondWord = mutableStateOf("Kapitelnummer")
        setNamePair(320, 2f) { secondWord.value }

        listOf("Kapitelnummer", "Folgennummer").forEach { word ->
            secondWord.value = word
            composeRule.waitForIdle()

            assertTrue(
                "Titel is not above $word",
                boundsDp(hasText(word)).top >= boundsDp(hasText("Titel")).bottom,
            )
            val results = mutableListOf<TextLayoutResult>()
            composeRule.onNode(hasText(word), useUnmergedTree = true)
                .fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult]
                .action
                ?.invoke(results)
            val layout = results.single()
            (0 until layout.lineCount - 1).forEach { line ->
                assertEquals("$word line $line", ' ', word[layout.getLineEnd(line) - 1])
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `stacked name pair buttons fill the width and keep the layout after a tap`() {
        val firstSelected = mutableStateOf(true)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                    Box(Modifier.width(320.dp)) {
                        ConnectedPair(
                            label = "Anzeige",
                            first = "Titel",
                            second = "Kapitelnummer",
                            firstSelected = firstSelected.value,
                            onSelect = { firstSelected.value = it },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        fun halfBounds(text: String): TestBounds = boundsDp(hasText(text) and hasClickAction())
        fun assertStackedFullWidth() {
            val first = halfBounds("Titel")
            val second = halfBounds("Kapitelnummer")
            assertEquals(272.dp, first.width)
            assertEquals(272.dp, second.width)
            assertEquals(first.left, second.left)
            assertEquals(first.right, second.right)
            assertTrue("Titel is not above Kapitelnummer", second.top >= first.bottom)
        }

        val firstBefore = halfBounds("Titel")
        val secondBefore = halfBounds("Kapitelnummer")
        assertStackedFullWidth()

        composeRule.onNode(hasText("Kapitelnummer") and hasClickAction()).performClick()
        composeRule.waitForIdle()

        assertEquals(false, firstSelected.value)
        assertEquals(firstBefore, halfBounds("Titel"))
        assertEquals(secondBefore, halfBounds("Kapitelnummer"))
        assertStackedFullWidth()
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNode(hasText("Kapitelnummer"), useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        assertEquals(1, results.single().lineCount)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `namePairsStaySideBySideAtNormalSize`() {
        setNamePair(411, 1f) { "Kapitelnummer" }

        assertEquals(
            boundsDp(hasText("Titel")).top,
            boundsDp(hasText("Kapitelnummer")).top,
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `singleChoiceChipsAreRadioButtonsAndIgnoreTheActiveChip`() {
        val selections = mutableListOf<Int>()
        composeRule.setContent {
            TachiyomiPreviewTheme {
                var selectedIndex by remember { mutableStateOf(1) }
                SingleChoiceChips(
                    label = "Sort by",
                    options = persistentListOf("Source order", "Episode number", "Name"),
                    selectedIndex = selectedIndex,
                    onSelect = {
                        selectedIndex = it
                        selections += it
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasContentDescription("Sort by")).assert(isSelectableGroup())
        composeRule.onNodeWithText("Episode number").assertIsSelected()
        composeRule.onNodeWithText("Source order").assertIsNotSelected()
        val radios = composeRule.onAllNodes(
            hasRadioRole() and hasAnyAncestor(hasContentDescription("Sort by")),
        ).fetchSemanticsNodes().size
        assertEquals(3, radios)

        composeRule.onNodeWithText("Episode number").performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<Int>(), selections)

        composeRule.onNodeWithText("Name").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(2), selections)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `connectedPairIgnoresTheSelectedHalf`() {
        val selections = mutableListOf<Boolean>()
        composeRule.setContent {
            TachiyomiPreviewTheme {
                var firstSelected by remember { mutableStateOf(true) }
                ConnectedPair(
                    label = "Order",
                    first = "First to last",
                    second = "Last to first",
                    firstSelected = firstSelected,
                    onSelect = {
                        firstSelected = it
                        selections += it
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasContentDescription("Order")).assert(isSelectableGroup())
        composeRule.onNodeWithText("First to last").assertIsSelected()
        composeRule.onNodeWithText("Last to first").assertIsNotSelected()

        composeRule.onNodeWithText("First to last").performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<Boolean>(), selections)

        composeRule.onNodeWithText("Last to first").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(false), selections)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `connectedPairTakesATapInItsOuterCorners`() {
        val selections = mutableListOf<Boolean>()
        composeRule.setContent {
            TachiyomiPreviewTheme {
                var firstSelected by remember { mutableStateOf(true) }
                ConnectedPair(
                    label = "Order",
                    first = "First to last",
                    second = "Last to first",
                    firstSelected = firstSelected,
                    onSelect = {
                        firstSelected = it
                        selections += it
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Last to first").performTouchInput {
            click(Offset(width - 1.dp.toPx(), 1.dp.toPx()))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("First to last").performTouchInput {
            click(Offset(1.dp.toPx(), 1.dp.toPx()))
        }
        composeRule.waitForIdle()

        assertEquals(listOf(false, true), selections)
    }

    @Test
    fun `coverSheetBlendsTheTwoSheetSurfaces`() {
        val app = TachiyomiColorScheme.getColorScheme(isDark = false, isAmoled = false)
        val cover = TachiyomiColorScheme.getColorScheme(isDark = true, isAmoled = false)

        val merged = entrySheetScheme(app, cover, isDark = false)

        assertEquals(
            CoverThemeColorUtils.blend(app.surfaceContainer, cover.primary, 0.08f),
            merged.surfaceContainer,
        )
        assertEquals(
            CoverThemeColorUtils.blend(app.surfaceContainerHigh, cover.primary, 0.08f),
            merged.surfaceContainerHigh,
        )
        assertEquals(app.surfaceContainerHighest, merged.surfaceContainerHighest)
        assertEquals(app.outlineVariant, merged.outlineVariant)
    }

    @Test
    fun `coverSheetKeepsAReadableCoverPrimary`() {
        val app = lightColorScheme(
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            primary = Color.Red,
            onPrimary = Color.White,
        )
        val cover = lightColorScheme(primary = Color.Black, onPrimary = Color.White)

        val merged = entrySheetScheme(app, cover, isDark = false)

        assertEquals(Color.Black, merged.primary)
        assertEquals(Color.White, merged.onPrimary)
    }

    @Test
    fun `coverSheetFallsBackToTheAppPrimary`() {
        val app = lightColorScheme(
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            primary = Color.Black,
            onPrimary = Color.White,
        )
        val cover = lightColorScheme(primary = Color.White, onPrimary = Color.Black)

        val merged = entrySheetScheme(app, cover, isDark = false)

        assertEquals(app.primary, merged.primary)
        assertEquals(app.onPrimary, merged.onPrimary)
    }

    @Test
    fun `coverSheetAdjustsThePrimaryWhenTheAppPrimaryFailsToo`() {
        val app = lightColorScheme(
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            primary = Color.White,
            onPrimary = Color.Black,
        )
        val cover = lightColorScheme(primary = Color.White, onPrimary = Color.Black)

        val merged = entrySheetScheme(app, cover, isDark = false)

        val tinted = CoverThemeColorUtils.blend(app.surfaceContainer, cover.primary, 0.08f)
        assertEquals(CoverThemeColorUtils.ensureReadable(app.primary, tinted), merged.primary)
        assertEquals(CoverThemeColorUtils.bestOnColor(merged.primary), merged.onPrimary)
    }

    @Test
    fun `badgeColorsAreClearWithAGrayCover`() {
        val bases = listOf(
            TachiyomiColorScheme,
            NordColorScheme,
            DoomColorScheme,
            MatrixColorScheme,
            LavenderColorScheme,
            TidalWaveColorScheme,
            YinYangColorScheme,
            TakoColorScheme,
        )
        for (base in bases) {
            for (isDark in listOf(false, true)) {
                val app = base.getColorScheme(isDark = isDark, isAmoled = false)
                listOf(Color.LightGray, Color.Gray).forEach { seed ->
                    val cover = CoverThemeColorUtils.buildTokens(seed, isDark).applyTo(app)
                    val scheme = entrySheetScheme(app, cover, isDark)
                    listOf(scheme.secondary, scheme.tertiary).forEach { badge ->
                        assertTrue(
                            "${base::class.simpleName} badge $badge, seed $seed, dark=$isDark " +
                                "is ${contrastRatio(scheme.surfaceContainerHighest, badge)}",
                            contrastRatio(scheme.surfaceContainerHighest, badge) >= 3.0,
                        )
                    }
                }
            }
        }
    }

    private val badgeRiskThemes = listOf(
        CloudflareColorScheme,
        CottoncandyColorScheme,
        LavenderColorScheme,
        NordColorScheme,
        SapphireColorScheme,
        TidalWaveColorScheme,
        TakoColorScheme,
        TealTurqoiseColorScheme,
        YinYangColorScheme,
    )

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

    /** Shows one card for each theme, mode and cover. Gives the app colors and the badge colors of each card. */
    private fun setThemedCards(covers: List<String?>): Map<String, Pair<ColorScheme, ColorScheme>> {
        val schemes = mutableMapOf<String, Pair<ColorScheme, ColorScheme>>()
        composeRule.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (base in badgeRiskThemes) {
                    for (isDark in listOf(false, true)) {
                        for (cover in covers) {
                            val name = "${base::class.simpleName} dark=$isDark cover=$cover"
                            val app = remember { base.getColorScheme(isDark = isDark, isAmoled = false) }
                            MaterialTheme(colorScheme = app) {
                                CoverCard(
                                    cover = cover,
                                    startBadges = { schemes[name] = app to MaterialTheme.colorScheme },
                                )
                            }
                        }
                    }
                }
            }
        }
        return schemes
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `badgeColorsAreClearWithNoCoverAndNoCoverTheme`() {
        val requests = answerCovers { ErrorResult(null, it, IOException("recorded")) }
        val schemes = setThemedCards(covers = listOf(null, "failed"))
        composeRule.waitUntil(timeoutMillis = 5_000) { requests.size >= 18 }
        composeRule.waitForIdle()

        val failures = mutableListOf<String>()
        for ((name, colors) in schemes) {
            val (app, card) = colors
            val badges = listOf(
                Triple("secondary", app.secondary, card.secondary to card.onSecondary),
                Triple("tertiary", app.tertiary, card.tertiary to card.onTertiary),
            )
            for ((badge, appColor, shown) in badges) {
                val (color, textColor) = shown
                val ratio = contrastRatio(card.surfaceContainerHighest, color)
                if (ratio < 3.0) failures += "$name $badge is $ratio"
                val textRatio = contrastRatio(color, textColor)
                if (color != appColor && textRatio < 4.5) failures += "$name $badge text is $textRatio"
            }
        }
        assertEquals(36, schemes.size)
        assertEquals("", failures.joinToString("\n"))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `badgeColorsStayTheThemeColorsOnALoadedCover`() {
        val requests = answerCovers {
            SuccessResult(image = ColorImage(Color.White.toArgb()), request = it, dataSource = DataSource.MEMORY)
        }
        val schemes = setThemedCards(covers = listOf("loaded"))
        composeRule.waitUntil(timeoutMillis = 5_000) { requests.size >= 18 }
        composeRule.waitForIdle()

        assertEquals(18, schemes.size)
        for ((name, colors) in schemes) {
            val (app, card) = colors
            assertEquals(
                name,
                listOf(app.secondary, app.onSecondary, app.tertiary, app.onTertiary),
                listOf(card.secondary, card.onSecondary, card.tertiary, card.onTertiary),
            )
        }
    }

    @Test
    fun `coverSheetTextStaysReadable`() {
        val bases = listOf(TachiyomiColorScheme, NordColorScheme, DoomColorScheme, MatrixColorScheme)
        for (base in bases) {
            for ((isDark, isAmoled) in listOf(false to false, true to false, true to true)) {
                val app = base.getColorScheme(isDark = isDark, isAmoled = isAmoled)
                val cover = CoverThemeColorUtils.buildTokens(
                    seed = app.surfaceContainer,
                    isDark = isDark,
                ).applyTo(app)
                val merged = entrySheetScheme(app, cover, isDark)
                val track = filterTrack(merged.surfaceContainer, merged, isDark).color
                val pairs = listOf(
                    Triple("primary on sheet", merged.primary, merged.surfaceContainer),
                    Triple("primary on tab row", merged.primary, merged.surfaceContainerHigh),
                    Triple("onSurface on sheet", merged.onSurface, merged.surfaceContainer),
                    Triple("onSurface on unselected half", merged.onSurface, merged.surfaceContainerHighest),
                    Triple("onSurfaceVariant on sheet", merged.onSurfaceVariant, merged.surfaceContainer),
                    Triple("onSurfaceVariant on tab row", merged.onSurfaceVariant, merged.surfaceContainerHigh),
                    Triple("onSurfaceVariant on track", merged.onSurfaceVariant, track),
                    Triple("text on selected half", merged.onSecondaryContainer, merged.secondaryContainer),
                )
                for ((name, text, background) in pairs) {
                    val ratio = contrastRatio(background, text.compositeOver(background))
                    assertTrue(
                        "${base::class.simpleName} dark=$isDark amoled=$isAmoled $name is $ratio",
                        ratio >= 4.5,
                    )
                }
            }
        }
    }

    private fun bodyHeightDp(): Dp = with(composeRule.density) {
        composeRule.onNodeWithTag("body", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.height.toDp()
    }

    private fun assertHeightNear(actual: Dp, expected: Dp) {
        assertTrue(
            "expected $expected but was $actual",
            kotlin.math.abs(actual.value - expected.value) <= 1f,
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `fixedHeightKeepsTheTallestTabHeightOnEveryTab`() {
        val heights = listOf(100.dp, 200.dp, 50.dp)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                val pagerState = rememberPagerState { 3 }
                Column(Modifier.testTag("body").heightIn(max = 400.dp)) {
                    TabbedSettingsSheetContent(
                        tabTitles = persistentListOf("Filter", "Sort", "Display"),
                        pagerState = pagerState,
                        hasFooter = false,
                        fixedHeight = true,
                    ) { page ->
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Spacer(Modifier.height(heights[page]))
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val firstHeight = bodyHeightDp()
        val spaceBelowTabs = with(composeRule.density) {
            val bodyBottom = composeRule.onNodeWithTag("body", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot.bottom
            val tabBottom = composeRule.onNodeWithText("Filter")
                .fetchSemanticsNode().boundsInRoot.bottom
            (bodyBottom - tabBottom).toDp()
        }
        assertTrue(
            "space below tabs was $spaceBelowTabs",
            spaceBelowTabs >= 200.dp && spaceBelowTabs <= 203.dp,
        )

        composeRule.onNodeWithText("Sort").performClick()
        composeRule.waitForIdle()
        assertHeightNear(bodyHeightDp(), firstHeight)

        composeRule.onNodeWithText("Display").performClick()
        composeRule.waitForIdle()
        assertHeightNear(bodyHeightDp(), firstHeight)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `fixedHeightStopsAtTheMaximumHeight`() {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                val pagerState = rememberPagerState { 3 }
                Column(Modifier.testTag("body").heightIn(max = 400.dp)) {
                    TabbedSettingsSheetContent(
                        tabTitles = persistentListOf("Filter", "Sort", "Display"),
                        pagerState = pagerState,
                        hasFooter = false,
                        fixedHeight = true,
                    ) { page ->
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Spacer(Modifier.height(600.dp))
                            Text("last$page")
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        assertHeightNear(bodyHeightDp(), 400.dp)

        composeRule.onNodeWithText("Display").performClick()
        composeRule.waitForIdle()
        assertHeightNear(bodyHeightDp(), 400.dp)

        composeRule.onNodeWithText("last2").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `fixedHeightFollowsAContentChange`() {
        var grown by mutableStateOf(false)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                val pagerState = rememberPagerState { 3 }
                Column(Modifier.testTag("body").heightIn(max = 400.dp)) {
                    TabbedSettingsSheetContent(
                        tabTitles = persistentListOf("Filter", "Sort", "Display"),
                        pagerState = pagerState,
                        hasFooter = false,
                        fixedHeight = true,
                    ) { page ->
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Spacer(Modifier.height(if (page == 0 && grown) 250.dp else 100.dp))
                            Text("page$page")
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val before = bodyHeightDp()

        grown = true
        composeRule.waitForIdle()

        assertTrue("body did not grow: $before -> ${bodyHeightDp()}", bodyHeightDp() > before)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `tabsWithoutFixedHeightResizePerTab`() {
        val heights = listOf(100.dp, 200.dp, 50.dp)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                val pagerState = rememberPagerState { 3 }
                Column(Modifier.testTag("body").heightIn(max = 400.dp)) {
                    TabbedSettingsSheetContent(
                        tabTitles = persistentListOf("Filter", "Sort", "Display"),
                        pagerState = pagerState,
                        hasFooter = false,
                        fixedHeight = false,
                    ) { page ->
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Spacer(Modifier.height(heights[page]))
                            Text("page$page")
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val before = bodyHeightDp()

        composeRule.onNodeWithText("Sort").performClick()
        composeRule.waitForIdle()

        assertTrue("body did not resize: $before -> ${bodyHeightDp()}", bodyHeightDp() > before)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `aWideSwitchMovesBelowTheName`() {
        // As wide as a switch with long translated words. 411 - 12 gap - 136 for the name leaves 263.
        var endWidth by mutableStateOf(262.dp)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                SideOrBelowRow(
                    minStartWidth = 136.dp,
                    forceBelow = false,
                    modifier = Modifier.width(411.dp).testTag("row"),
                    start = { Text("Name", Modifier.testTag("start")) },
                    end = { Box(Modifier.testTag("end").size(width = endWidth, height = 48.dp)) },
                )
            }
        }
        composeRule.waitForIdle()
        fun bounds(tag: String) = composeRule.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertTrue("a 262 dp end is not beside the name", bounds("end").top < bounds("start").bottom)

        endWidth = 264.dp
        composeRule.waitForIdle()
        val row = bounds("row")
        val end = bounds("end")
        assertTrue("a 264 dp end is not below the name", end.top >= bounds("start").bottom)
        assertTrue("end ${end.left}..${end.right} leaves the row", end.left >= row.left && end.right <= row.right)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeNameHalvesSendTheirDisplayMode`() {
        val modes = mutableListOf<Long>()
        var current by mutableStateOf(anime)
        setEpisodeSheet(anime = { current }, onDisplayModeChanged = { modes += it })
        composeRule.onNodeWithText(text(MR.strings.action_display)).performClick()
        composeRule.waitForIdle()
        val group = text(AYMR.strings.entry_sheet_name_episodes_by)

        word(group, text(MR.strings.show_title)).performClick()
        word(group, text(AYMR.strings.show_episode_number)).performClick()
        assertEquals(listOf(Anime.EPISODE_DISPLAY_NUMBER), modes)

        current = anime.copy(episodeFlags = Anime.EPISODE_DISPLAY_NUMBER)
        composeRule.waitForIdle()
        word(group, text(AYMR.strings.show_episode_number)).performClick()
        word(group, text(MR.strings.show_title)).performClick()
        assertEquals(listOf(Anime.EPISODE_DISPLAY_NUMBER, Anime.EPISODE_DISPLAY_NAME), modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterNameHalvesSendTheirDisplayMode`() {
        val modes = mutableListOf<Long>()
        setChapterSheet(onDisplayModeChanged = { modes += it })
        composeRule.onNodeWithText(text(MR.strings.action_display)).performClick()
        composeRule.waitForIdle()
        val group = text(AYMR.strings.entry_sheet_name_chapters_by)

        word(group, text(MR.strings.show_title)).performClick()
        word(group, text(MR.strings.show_chapter_number)).performClick()

        assertEquals(listOf(Manga.CHAPTER_DISPLAY_NUMBER), modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterTitleHalfSendsTheNameMode`() {
        val modes = mutableListOf<Long>()
        setChapterSheet(
            manga = { manga.copy(chapterFlags = Manga.CHAPTER_DISPLAY_NUMBER) },
            onDisplayModeChanged = { modes += it },
        )
        composeRule.onNodeWithText(text(MR.strings.action_display)).performClick()
        composeRule.waitForIdle()
        val group = text(AYMR.strings.entry_sheet_name_chapters_by)

        word(group, text(MR.strings.show_chapter_number)).performClick()
        word(group, text(MR.strings.show_title)).performClick()

        assertEquals(listOf(Manga.CHAPTER_DISPLAY_NAME), modes)
    }

    private fun orderLabel(kind: EntrySortKind, firstNumber: Double, firstSourceOrder: Long) = when (kind) {
        EntrySortKind.SOURCE -> text(
            if (firstSourceOrder == 0L) {
                AYMR.strings.entry_sheet_first_to_last
            } else {
                AYMR.strings.entry_sheet_last_to_first
            },
        )
        EntrySortKind.NUMBER -> text(
            if (firstNumber == 1.0) {
                AYMR.strings.entry_sheet_number_ascending
            } else {
                AYMR.strings.entry_sheet_number_descending
            },
            "3",
        )
        // Number 1 is also the newest upload and the first name in the fixtures.
        EntrySortKind.DATE -> text(
            if (firstNumber == 1.0) {
                AYMR.strings.entry_sheet_newest_first
            } else {
                AYMR.strings.entry_sheet_oldest_first
            },
        )
        EntrySortKind.NAME -> text(
            if (firstNumber == 1.0) AYMR.strings.entry_sheet_a_to_z else AYMR.strings.entry_sheet_z_to_a,
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `episodeOrderLabelsDescribeTheSortedList`() {
        val fixtures = listOf(
            Episode.create().copy(id = 1L, sourceOrder = 0L, episodeNumber = 3.0, dateUpload = 100L, name = "Charlie"),
            Episode.create().copy(id = 2L, sourceOrder = 1L, episodeNumber = 1.0, dateUpload = 300L, name = "Alpha"),
            Episode.create().copy(id = 3L, sourceOrder = 2L, episodeNumber = 2.0, dateUpload = 200L, name = "Bravo"),
        )
        var mode by mutableStateOf(Anime.EPISODE_SORTING_SOURCE)
        var descending by mutableStateOf(true)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Column {
                    EpisodeSheetSortPage(
                        sortingMode = mode,
                        sortDescending = descending,
                        highestNumber = 3.0,
                        first = null,
                        sortIsDefault = false,
                        onResetSort = {},
                        onSortModeChanged = {},
                    )
                }
            }
        }
        val group = text(AYMR.strings.entry_sheet_sort_by)

        for (sortingMode in listOf(
            Anime.EPISODE_SORTING_SOURCE,
            Anime.EPISODE_SORTING_NUMBER,
            Anime.EPISODE_SORTING_UPLOAD_DATE,
            Anime.EPISODE_SORTING_ALPHABET,
        )) {
            for (direction in listOf(true, false)) {
                mode = sortingMode
                descending = direction
                composeRule.waitForIdle()
                val sorter = getEpisodeSort(Anime.create().copy(episodeFlags = sortingMode), direction)
                val first = fixtures.sortedWith(sorter).first()

                val label = orderLabel(episodeSortKind(sortingMode), first.episodeNumber, first.sourceOrder)
                word(group, label).assertIsSelected()
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `chapterOrderLabelsDescribeTheSortedList`() {
        val fixtures = listOf(
            Chapter.create().copy(id = 1L, sourceOrder = 0L, chapterNumber = 3.0, dateUpload = 100L, name = "Charlie"),
            Chapter.create().copy(id = 2L, sourceOrder = 1L, chapterNumber = 1.0, dateUpload = 300L, name = "Alpha"),
            Chapter.create().copy(id = 3L, sourceOrder = 2L, chapterNumber = 2.0, dateUpload = 200L, name = "Bravo"),
        )
        var mode by mutableStateOf(Manga.CHAPTER_SORTING_SOURCE)
        var descending by mutableStateOf(true)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Column {
                    ChapterSheetSortPage(
                        sortingMode = mode,
                        sortDescending = descending,
                        highestNumber = 3.0,
                        first = null,
                        sortIsDefault = false,
                        onResetSort = {},
                        onSortModeChanged = {},
                    )
                }
            }
        }
        val group = text(AYMR.strings.entry_sheet_sort_by)

        for (sortingMode in listOf(
            Manga.CHAPTER_SORTING_SOURCE,
            Manga.CHAPTER_SORTING_NUMBER,
            Manga.CHAPTER_SORTING_UPLOAD_DATE,
            Manga.CHAPTER_SORTING_ALPHABET,
        )) {
            for (direction in listOf(true, false)) {
                mode = sortingMode
                descending = direction
                composeRule.waitForIdle()
                val sorter = getChapterSort(Manga.create().copy(chapterFlags = sortingMode), direction)
                val first = fixtures.sortedWith(sorter).first()

                val label = orderLabel(chapterSortKind(sortingMode), first.chapterNumber, first.sourceOrder)
                word(group, label).assertIsSelected()
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeResetPassesFalseWithDownloadedOnlyOff`() {
        setDownloadedOnly(false)
        val resets = mutableListOf<Boolean>()
        setEpisodeSheet(onResetFilters = { resets += it })

        composeRule.onNode(hasText(resetWord) and inPageWith(bookmarkedRow)).performClick()

        assertEquals(listOf(false), resets)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterResetPassesTrueWithDownloadedOnlyOn`() {
        setDownloadedOnly(true)
        val resets = mutableListOf<Boolean>()
        setChapterSheet(onResetFilters = { resets += it })

        composeRule.onNode(hasText(resetWord) and inPageWith(bookmarkedRow)).performClick()

        assertEquals(listOf(true), resets)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeFilterTabHasNoBadgeWithNoFilter`() {
        setEpisodeSheet(anime = { anime.copy(episodeFlags = 0L) })

        composeRule.onNodeWithText(text(MR.strings.action_filter)).assertTextEquals(text(MR.strings.action_filter))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterFilterTabHasNoBadgeWithNoFilter`() {
        setChapterSheet(manga = { manga.copy(chapterFlags = 0L) })

        composeRule.onNodeWithText(text(MR.strings.action_filter)).assertTextEquals(text(MR.strings.action_filter))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterLongTitleKeepsBothFooterActionsVisible`() {
        val title = "A long title ".repeat(10)
        setChapterSheet(manga = { manga.copy(title = title) })

        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_only_for, title)).assertIsDisplayed()
        composeRule.onNodeWithText(resetToDefaultsWord).assertIsDisplayed()
        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h420dp")
    fun `newUiSheetTallerThanTheCapKeepsTheTabRowAndFooterInPlace`() {
        setEpisodeSheet(episodes = (1L..40L).map { episode(it) })
        val tabTitle = text(MR.strings.action_filter)
        val lastRow = text(AYMR.strings.filler)
        fun tabTop() = composeRule.onNodeWithText(tabTitle).getUnclippedBoundsInRoot().top
        val footer = composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default))

        val filterTabTop = tabTop()
        composeRule.onNodeWithContentDescription(lastRow).assertIsNotDisplayed()
        footer.assertIsDisplayed()

        for (tab in listOf(MR.strings.action_sort, MR.strings.action_display)) {
            composeRule.onNodeWithText(text(tab)).performClick()
            composeRule.waitForIdle()
            assertEquals(filterTabTop, tabTop())
            footer.assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterSheetKeepsTheTabRowInPlaceOnEveryTab`() {
        setChapterSheet()
        val tabTitle = text(MR.strings.action_filter)
        fun tabTop() = composeRule.onNodeWithText(tabTitle).getUnclippedBoundsInRoot().top
        val footer = composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default))
        val filterTabTop = tabTop()

        for (tab in listOf(MR.strings.action_sort, MR.strings.action_display)) {
            openTab(tab)
            assertEquals(filterTabTop, tabTop())
            footer.assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSampleThumbnailLoadsOnlyWhenThumbnailsAreOn`() {
        val url = "https://example.org/1.jpg"
        val requests = CopyOnWriteArrayList<Any>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context)
                .components {
                    add(
                        Interceptor { chain ->
                            requests += chain.request.data
                            ErrorResult(null, chain.request, IOException("recorded"))
                        },
                    )
                }
                .build(),
        )
        val withPicture = episode(1).let { it.copy(episode = it.episode.copy(previewUrl = url)) }
        var shown by mutableStateOf(anime.copy(episodeFlags = Anime.EPISODE_SHOW_NOT_PREVIEWS))
        setEpisodeSheet(anime = { shown }, episodes = listOf(withPicture))
        openTab(MR.strings.action_display)

        assertEquals(emptyList<Any>(), requests.toList())

        shown = anime.copy(episodeFlags = Anime.EPISODE_SHOW_PREVIEWS)
        composeRule.waitForIdle()
        composeRule.waitUntil { requests.isNotEmpty() }

        assertEquals(listOf<Any>(url), requests.toList())
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeDisplaySwitchesTurnBothSettingsBackOn`() {
        val previews = mutableListOf<Long>()
        val summaries = mutableListOf<Long>()
        val off = anime.copy(episodeFlags = Anime.EPISODE_SHOW_NOT_PREVIEWS or Anime.EPISODE_SHOW_NOT_SUMMARIES)
        setEpisodeSheet(
            anime = { off },
            onShowPreviewsEnabled = { previews += it },
            onShowSummariesEnabled = { summaries += it },
        )
        openTab(MR.strings.action_display)

        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_thumbnails)).performClick()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_summaries)).performClick()

        assertEquals(listOf(Anime.EPISODE_SHOW_PREVIEWS), previews)
        assertEquals(listOf(Anime.EPISODE_SHOW_SUMMARIES), summaries)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiControlsShowAPrimaryOutlineOnKeyboardFocus`() {
        lateinit var inputModeManager: InputModeManager
        var primary = Color.Unspecified
        composeRule.setContent {
            TachiyomiPreviewTheme {
                inputModeManager = LocalInputModeManager.current
                primary = MaterialTheme.colorScheme.primary
                Column {
                    SingleChoiceChips(
                        label = "Sort by",
                        options = persistentListOf("Source order", "Name"),
                        selectedIndex = 0,
                        onSelect = {},
                    )
                    ConnectedPair(
                        label = "Order",
                        first = "First to last",
                        second = "Last to first",
                        firstSelected = true,
                        onSelect = {},
                    )
                    EntryOnlyForFooter(title = "Fixture Anime", onSetAsDefault = {})
                }
            }
        }
        // A clickable control does not take focus in touch mode.
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }

        val controls = listOf(
            "chip" to composeRule.onNodeWithText("Name"),
            "pair half" to composeRule.onNodeWithText("Last to first"),
            "footer button" to composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)),
        )
        val unfocused = controls.map { (_, node) -> topEdgeColor(node) }
        controls.forEachIndexed { index, (name, node) ->
            node.requestFocus()
            composeRule.waitForIdle()
            node.assertIsFocused()

            assertEquals("$name outline when focused", primary.toArgb(), topEdgeColor(node))
            assertNotEquals("$name outline when not focused", primary.toArgb(), unfocused[index])
        }
    }

    private fun half(group: String, name: String) = word(group, name)

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `episodePairChoosesSwapsAndReleases`() {
        val changes = mutableListOf<TriState>()
        var shown by mutableStateOf(anime.copy(episodeFlags = 0L))
        setEpisodeSheet(
            anime = { shown },
            onUnseenFilterChanged = { state ->
                changes += state
                val flag = when (state) {
                    TriState.DISABLED -> 0L
                    TriState.ENABLED_IS -> Anime.EPISODE_SHOW_UNSEEN
                    TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_SEEN
                }
                shown = shown.copy(episodeFlags = shown.episodeFlags and Anime.EPISODE_UNSEEN_MASK.inv() or flag)
            },
        )

        for (name in listOf("Unseen", "Seen", "Seen")) {
            half("Unseen", name).performClick()
            composeRule.waitForIdle()
        }

        assertEquals(listOf(TriState.ENABLED_IS, TriState.ENABLED_NOT, TriState.DISABLED), changes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `chapterPairChoosesAndReleases`() {
        val changes = mutableListOf<TriState>()
        setChapterSheet(
            manga = { manga.copy(chapterFlags = Manga.CHAPTER_SHOW_UNREAD) },
            onUnreadFilterChanged = { changes += it },
        )

        half("Unread", "Unread").performClick()

        assertEquals(listOf(TriState.DISABLED), changes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `eachEpisodePairCallsItsOwnFilter`() {
        val changes = mutableListOf<Pair<String, TriState>>()
        setEpisodeSheet(
            anime = { anime.copy(episodeFlags = 0L) },
            onUnseenFilterChanged = { changes += "unseen" to it },
            onDownloadFilterChanged = { changes += "download" to it },
            onBookmarkedFilterChanged = { changes += "bookmark" to it },
            onFillermarkedFilterChanged = { changes += "filler" to it },
        )

        half(unseenRow, seenHalf).performClick()
        half(downloadedRow, notDownloadedHalf).performClick()
        half(bookmarkedRow, notBookmarkedHalf).performClick()
        half(text(AYMR.strings.filler), text(AYMR.strings.entry_sheet_no_filler)).performClick()

        assertEquals(listOf("unseen", "download", "bookmark", "filler").map { it to TriState.ENABLED_NOT }, changes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `eachChapterPairCallsItsOwnFilter`() {
        val changes = mutableListOf<Pair<String, TriState>>()
        setChapterSheet(
            manga = { manga.copy(chapterFlags = 0L) },
            onUnreadFilterChanged = { changes += "unread" to it },
            onDownloadFilterChanged = { changes += "download" to it },
            onBookmarkedFilterChanged = { changes += "bookmark" to it },
        )

        half(unreadRow, readHalf).performClick()
        half(downloadedRow, notDownloadedHalf).performClick()
        half(bookmarkedRow, notBookmarkedHalf).performClick()

        assertEquals(listOf("unread", "download", "bookmark").map { it to TriState.ENABLED_NOT }, changes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `episodeHeaderShowsTheCountLine`() {
        val episodes = listOf(episode(1), episode(2), episode(3))
        setEpisodeSheet(
            anime = { anime.copy(episodeFlags = 0L) },
            episodes = episodes,
            visibleEpisodes = { episodes.take(1) },
        )

        composeRule.onNodeWithText("of 3 episodes").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `episodeHeaderNamesTheTwoFiltersThatHideAll`() {
        setEpisodeSheet(episodes = listOf(episode(1), episode(2), episode(3)), visibleEpisodes = { emptyList() })

        composeRule.onNodeWithText("None is unseen and not downloaded").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `resetIsDisabledWithNoActiveFilter`() {
        setEpisodeSheet(anime = { anime.copy(episodeFlags = 0L) }, episodes = listOf(episode(1)))

        composeRule.onNode(hasText(resetWord) and inPageWith(bookmarkedRow)).assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `lockedDownloadedPairDisablesBothHalves`() {
        setDownloadedOnly(true)
        setEpisodeSheet(anime = { anime.copy(episodeFlags = 0L) })

        half("Downloaded", "Not downloaded").assertIsNotEnabled()
        half("Downloaded", "Downloaded").assertIsSelected().assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `rangeRowShowsAbove100Episodes`() {
        setEpisodeSheet(episodes = (1L..101L).map { episode(it) })

        composeRule.onNodeWithContentDescription("Episodes").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `chapterFooterPutsItsActionsAtBothEnds`() {
        setChapterSheet()

        fun bounds(label: String) =
            composeRule.onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val gap = bounds("Set as default").left - bounds("Reset to defaults").right

        assertTrue("the actions are $gap apart", gap > 60.dp)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun `theCoverPageHasTheHeightOfTheBody`() {
        var visible by mutableStateOf(false)
        composeRule.setContent {
            Column(Modifier.heightIn(max = 500.dp).testTag("sheet")) {
                SettingsSheetBody(
                    footer = { Text("footer", Modifier.height(40.dp)) },
                    coverPage = { Box(Modifier.fillMaxSize().testTag("cover")) },
                    coverPageVisible = visible,
                ) {
                    Text("body", Modifier.height(300.dp))
                }
            }
        }
        composeRule.onNodeWithTag("cover").assertDoesNotExist()
        val body = boundsDp(hasTestTag("sheet"))
        assertEquals(340.dp, body.height)

        visible = true
        composeRule.waitForIdle()

        assertEquals(body, boundsDp(hasTestTag("sheet")))
        assertEquals(body, boundsDp(hasTestTag("cover")))
        composeRule.onNodeWithText("body").assertDoesNotExist()
        composeRule.onNodeWithText("footer").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `tabsScrollSidewaysFromLargeText`() {
        var fontScale by mutableStateOf(1.5f)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    TabbedSettingsSheetContent(
                        tabTitles = persistentListOf("Filter", "Sort", "Display"),
                        pagerState = rememberPagerState { 3 },
                        hasFooter = false,
                        largeTextLayout = true,
                    ) { Text("page") }
                }
            }
        }
        fun scrollingTabRows() = composeRule
            .onAllNodes(hasScrollAction() and hasAnyDescendant(hasText("Filter")))

        scrollingTabRows().assertCountEquals(1)

        fontScale = 1.4f
        composeRule.waitForIdle()
        scrollingTabRows().assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun `aTapOnTheCoverPageReachesNothingBelow`() {
        var visible by mutableStateOf(true)
        var footerTaps = 0
        composeRule.setContent {
            Column(Modifier.heightIn(max = 500.dp).testTag("sheet")) {
                SettingsSheetBody(
                    footer = { Box(Modifier.fillMaxWidth().height(40.dp).clickable { footerTaps++ }) },
                    coverPage = { Box(Modifier.fillMaxSize()) },
                    coverPageVisible = visible,
                ) {
                    Text("body", Modifier.height(300.dp))
                }
            }
        }
        fun tapTheFooterPlace() {
            composeRule.onNodeWithTag("sheet").performTouchInput {
                click(Offset(centerX, height - 20.dp.toPx()))
            }
            composeRule.waitForIdle()
        }

        tapTheFooterPlace()
        assertEquals(0, footerTaps)

        visible = false
        composeRule.waitForIdle()
        tapTheFooterPlace()
        assertEquals(1, footerTaps)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `theRangeRowShowsFromAlone`() {
        setEpisodeSheet(episodes = manyEpisodes, range = EntryNumberRange(801, null))

        composeRule.onNodeWithContentDescription(rangeRow)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "From 801"))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `theRangeRowShowsUpToAlone`() {
        setEpisodeSheet(episodes = manyEpisodes, range = EntryNumberRange(null, 900))

        composeRule.onNodeWithContentDescription(rangeRow)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Up to 900"))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `episodeRangePageUsesEpisodeTexts`() {
        setEpisodeSheet(episodes = (1L..101L).map { episode(it) })

        openRange()
        composeRule.onNodeWithText("Show 101 episodes").assertIsEnabled()

        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_from_label))
            .performTextInput("500")
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_no_episodes_in_range)).assertExists()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_no_episodes_to_show)).assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `chapterFooterResetLeavesTheHeaderResetUncalled`() {
        var footer = 0
        var header = 0
        setChapterSheet(onResetToDefault = { footer++ }, onResetFilters = { header++ })

        composeRule.onNodeWithText(resetToDefaultsWord).performClick()
        composeRule.waitForIdle()

        assertEquals(1, footer)
        assertEquals(0, header)
    }

    private val rangeRow get() = text(AYMR.strings.episodes)
    private val rangeBack get() = text(MR.strings.action_bar_up_description)
    private val manyEpisodes get() = (1L..1_100L).map { episode(it) }

    private fun openRange(name: String = rangeRow) {
        composeRule.onNodeWithContentDescription(name).performClick()
        composeRule.waitForIdle()
    }

    private fun assertRangePageOpen(open: Boolean) =
        composeRule.onAllNodesWithContentDescription(rangeBack).assertCountEquals(if (open) 1 else 0)

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `noRangeRowAt100Episodes`() {
        setEpisodeSheet(episodes = (1L..100L).map { episode(it) })

        composeRule.onNodeWithContentDescription(rangeRow).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `anEmptyTitleReadsOfZeroEpisodes`() {
        setEpisodeSheet(anime = { anime.copy(episodeFlags = 0L) })

        composeRule.onNodeWithText("of 0 episodes").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `theBlockAppliesOnlyWithTheButton`() {
        val ranges = mutableListOf<EntryNumberRange?>()
        setEpisodeSheet(episodes = manyEpisodes, onRangeChanged = { ranges += it })

        openRange()
        composeRule.onNodeWithText("Show 1,100 episodes").assertIsDisplayed()
        composeRule.onNodeWithText("801–900").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription(rangeBack).performScrollTo().performClick()
        composeRule.waitForIdle()
        assertRangePageOpen(false)
        assertEquals(emptyList<EntryNumberRange?>(), ranges)

        openRange()
        composeRule.onNodeWithText("801–900").performScrollTo().performClick()
        composeRule.onNodeWithText("Show 100 episodes").performClick()
        composeRule.waitForIdle()
        assertRangePageOpen(false)
        assertEquals(listOf<EntryNumberRange?>(EntryNumberRange(801, 900)), ranges)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `clearAndTheCrossSetAll`() {
        val ranges = mutableListOf<EntryNumberRange?>()
        setEpisodeSheet(
            episodes = manyEpisodes,
            range = EntryNumberRange(801, 900),
            onRangeChanged = { ranges += it },
        )

        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_clear)).performClick()
        assertEquals(listOf<EntryNumberRange?>(null), ranges)

        openRange()
        composeRule.onNodeWithText(text(AYMR.strings.browse_recent_searches_clear)).performClick()
        composeRule.waitForIdle()
        assertRangePageOpen(false)
        assertEquals(listOf<EntryNumberRange?>(null, null), ranges)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `chapterRangePageUsesChapterTexts`() {
        val numbers = (1..101).map { it.toDouble() }
        setChapterSheet(shownCount = ShownCount(101, 101), rangeRows = RangeRows(numbers, numbers))

        openRange(text(MR.strings.chapters))
        composeRule.onNodeWithText("Show 101 chapters").assertIsEnabled()

        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_from_label))
            .performTextInput("500")
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_no_chapters_in_range)).assertExists()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_no_chapters_to_show)).assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `theDraftSurvivesStateRestoration`() {
        val restoration = StateRestorationTester(composeRule)
        setEpisodeSheet(episodes = manyEpisodes, setContent = restoration::setContent)
        openRange()
        composeRule.onNodeWithText("801–900").performScrollTo().performClick()
        composeRule.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()

        assertRangePageOpen(true)
        composeRule.onNodeWithText("801–900").assertIsSelected()
        composeRule.onNodeWithText("Show 100 episodes").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `systemBackClosesOnlyTheRangePage`() {
        val ranges = mutableListOf<EntryNumberRange?>()
        setEpisodeSheet(episodes = manyEpisodes, onRangeChanged = { ranges += it })
        openRange()
        val dialog = ShadowDialog.getLatestDialog() as ComponentDialog

        composeRule.runOnIdle { dialog.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        assertRangePageOpen(false)
        assertEquals(emptyList<EntryNumberRange?>(), ranges)
        composeRule.onNodeWithText(setAsDefaultWord).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `theSecondSystemBackClosesTheEpisodeSheet`() {
        var dismissals = 0
        setEpisodeSheet(episodes = manyEpisodes, onDismissRequest = { dismissals++ })
        openRange()

        assertTheSecondBackDismisses { dismissals }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `theSecondSystemBackClosesTheChapterSheet`() {
        var dismissals = 0
        val numbers = (1..101).map { it.toDouble() }
        setChapterSheet(
            shownCount = ShownCount(101, 101),
            rangeRows = RangeRows(numbers, numbers),
            onDismissRequest = { dismissals++ },
        )
        openRange(text(MR.strings.chapters))

        assertTheSecondBackDismisses { dismissals }
    }

    private fun assertTheSecondBackDismisses(dismissals: () -> Int) {
        val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
        for (expected in 0..1) {
            composeRule.runOnIdle { dialog.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()

            assertRangePageOpen(false)
            assertEquals("dismissals after Back ${expected + 1}", expected, dismissals())
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `theRangeRowIsFourDpFromTheFirstPair`() {
        setEpisodeSheet(episodes = manyEpisodes)

        val range = composeRule.onNodeWithContentDescription(rangeRow).getUnclippedBoundsInRoot()
        val pair = half(unseenRow, unseenRow).getUnclippedBoundsInRoot()

        assertEquals(4f, (pair.top - range.bottom).value, 0.01f)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `theChapterTitleHasItsOwnFooterLine`() {
        setChapterSheet()
        val title = composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_only_for, "Fixture Manga"))
            .getUnclippedBoundsInRoot()

        for (action in listOf(resetToDefaultsWord, setAsDefaultWord)) {
            val bounds = composeRule.onNodeWithText(action).getUnclippedBoundsInRoot()
            assertTrue("$action is below the title", bounds.top >= title.bottom)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `aLongChapterTitleKeepsOnlyForVisible`() {
        val title = "A long title ".repeat(10)
        setChapterSheet(manga = { manga.copy(title = title) })
        val shown = text(AYMR.strings.entry_sheet_only_for, title)

        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(shown)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)

        val layout = results.single()
        assertEquals(1, layout.lineCount)
        assertTrue("the end of the title is cut", layout.isLineEllipsized(0))
        assertTrue(layout.getLineEnd(0, visibleEnd = true) > "Only for".length)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `cancellingSetAsDefaultSavesNothing`() {
        val saves = mutableListOf<Boolean>()
        var isEpisode by mutableStateOf(true)
        setBothSheets({ isEpisode }, saves)

        for (label in setAsDefaultLabels()) {
            openSetAsDefault()
            assertDefaultBox(label, checked = false)
            composeRule.onNodeWithText(label).performClick()
            composeRule.waitForIdle()
            assertDefaultBox(label, checked = true)
            composeRule.onNodeWithText(text(MR.strings.action_cancel)).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText(label).assertDoesNotExist()
            isEpisode = false
            composeRule.waitForIdle()
        }

        assertEquals(emptyList<Boolean>(), saves)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `confirmingSetAsDefaultPassesTheCheckbox`() {
        val saves = mutableListOf<Boolean>()
        var isEpisode by mutableStateOf(true)
        setBothSheets({ isEpisode }, saves)

        for (label in setAsDefaultLabels()) {
            for (checked in listOf(false, true)) {
                openSetAsDefault()
                if (checked) composeRule.onNodeWithText(label).performClick()
                composeRule.onNodeWithText(text(MR.strings.action_ok)).performClick()
                composeRule.waitForIdle()

                assertEquals("save on $label", listOf(checked), saves)
                saves.clear()
            }
            isEpisode = false
            composeRule.waitForIdle()
        }
    }

    private var primaryColor = 0

    private fun setAsDefaultLabels() = listOf(
        text(AYMR.strings.also_set_episode_settings_for_library),
        text(AYMR.strings.also_set_chapter_settings_for_library),
    )

    private fun openSetAsDefault() {
        composeRule.onNodeWithText(setAsDefaultWord).performClick()
        composeRule.waitForIdle()
    }

    /** The box has no semantics for its state, but only a checked box has the primary fill. */
    private fun assertDefaultBox(label: String, checked: Boolean) {
        val pixels = composeRule.onNodeWithText(label).captureToImage().toPixelMap()
        val filled = (0 until pixels.width).any { x -> pixels[x, pixels.height / 2].toArgb() == primaryColor }
        assertEquals("the box of $label is checked", checked, filled)
    }

    private fun setBothSheets(isEpisode: () -> Boolean, saves: MutableList<Boolean>) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                primaryColor = MaterialTheme.colorScheme.primary.toArgb()
                if (isEpisode()) {
                    EpisodeSettingsDialog(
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
                        onSetAsDefault = { saves += it },
                        newUi = true,
                    )
                } else {
                    ChapterSettingsDialog(
                        onDismissRequest = {},
                        manga = manga,
                        onDownloadFilterChanged = {},
                        onUnreadFilterChanged = {},
                        onBookmarkedFilterChanged = {},
                        scanlatorFilterActive = false,
                        onScanlatorFilterClicked = {},
                        onSortModeChanged = {},
                        onDisplayModeChanged = {},
                        onSetAsDefault = { saves += it },
                        onResetToDefault = {},
                        newUi = true,
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun resetOnPage(marker: String) =
        composeRule.onNode(hasText(resetWord) and inPageWith(marker))

    private fun episodeWithNumber(id: Long, name: String, number: Double) =
        episode(id, name).let { it.copy(episode = it.episode.copy(episodeNumber = number)) }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun episodeSortRowsSendTheirModeOnce() {
        val modes = mutableListOf<Long>()
        setEpisodeSheet(onSortModeChanged = { modes += it })
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)

        listOf(
            text(AYMR.strings.show_episode_number) to Anime.EPISODE_SORTING_NUMBER,
            text(AYMR.strings.entry_sheet_sort_upload_date) to Anime.EPISODE_SORTING_UPLOAD_DATE,
            text(AYMR.strings.entry_sheet_sort_source) to Anime.EPISODE_SORTING_SOURCE,
            text(AYMR.strings.entry_sheet_sort_name) to Anime.EPISODE_SORTING_ALPHABET,
        ).forEach { (name, _) ->
            word(sortBy, name).performClick()
            composeRule.waitForIdle()
        }

        assertEquals(
            listOf(
                Anime.EPISODE_SORTING_NUMBER,
                Anime.EPISODE_SORTING_UPLOAD_DATE,
                Anime.EPISODE_SORTING_SOURCE,
                Anime.EPISODE_SORTING_ALPHABET,
            ),
            modes,
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun chapterSortRowsSendTheirModeOnce() {
        val modes = mutableListOf<Long>()
        setChapterSheet(onSortModeChanged = { modes += it })
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)

        listOf(
            text(MR.strings.show_chapter_number),
            text(AYMR.strings.entry_sheet_sort_upload_date),
            text(AYMR.strings.entry_sheet_sort_source),
            text(AYMR.strings.entry_sheet_sort_name),
        ).forEach { name ->
            word(sortBy, name).performClick()
            composeRule.waitForIdle()
        }

        assertEquals(
            listOf(
                Manga.CHAPTER_SORTING_NUMBER,
                Manga.CHAPTER_SORTING_UPLOAD_DATE,
                Manga.CHAPTER_SORTING_SOURCE,
                Manga.CHAPTER_SORTING_ALPHABET,
            ),
            modes,
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun episodeSortHeaderNamesTheFirstItem() {
        val item1100 = episodeWithNumber(1, "Big One", 1100.0)
        val item125 = episodeWithNumber(2, "Half", 12.5)
        val special = episodeWithNumber(3, "Special", -1.0)
        val blank = episodeWithNumber(4, "", -1.0)
        val all = listOf(item1100, item125, special, blank)
        var visible by mutableStateOf(listOf(item1100))
        val current = anime.copy(episodeFlags = Anime.EPISODE_SORTING_NUMBER)
        setEpisodeSheet(anime = { current }, episodes = all, visibleEpisodes = { visible })
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        val firstInList = text(AYMR.strings.entry_sheet_first_in_list)

        composeRule.onNode(hasText(text(AYMR.strings.display_mode_episode, "1,100")) and inPageWith(sortBy))
            .assertExists()
        composeRule.onNode(hasText(firstInList) and inPageWith(sortBy)).assertExists()
        word(sortBy, text(AYMR.strings.entry_sheet_number_descending, "1,100")).assertExists()

        visible = listOf(item125)
        composeRule.waitForIdle()
        composeRule.onNode(hasText(text(AYMR.strings.display_mode_episode, "12.5")) and inPageWith(sortBy))
            .assertExists()

        visible = listOf(special)
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Special") and inPageWith(sortBy)).assertExists()

        visible = listOf(blank)
        composeRule.waitForIdle()
        composeRule.onNode(hasText(text(AYMR.strings.display_mode_episode, "-1")) and inPageWith(sortBy))
            .assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun chapterSortHeaderNamesTheFirstItem() {
        var current by mutableStateOf(ChapterSample("Big One", 1100.0, 0L))
        setChapterSheet(
            manga = { manga.copy(chapterFlags = Manga.CHAPTER_SORTING_NUMBER) },
            firstChapter = { current },
            highestChapterNumber = 1100.0,
        )
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        val firstInList = text(AYMR.strings.entry_sheet_first_in_list)

        composeRule.onNode(hasText(text(MR.strings.display_mode_chapter, "1,100")) and inPageWith(sortBy))
            .assertExists()
        composeRule.onNode(hasText(firstInList) and inPageWith(sortBy)).assertExists()
        word(sortBy, text(AYMR.strings.entry_sheet_number_descending, "1,100")).assertExists()

        current = ChapterSample("Half", 12.5, 0L)
        composeRule.waitForIdle()
        composeRule.onNode(hasText(text(MR.strings.display_mode_chapter, "12.5")) and inPageWith(sortBy))
            .assertExists()

        current = ChapterSample("Special", -1.0, 0L)
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Special") and inPageWith(sortBy)).assertExists()

        current = ChapterSample("", -1.0, 0L)
        composeRule.waitForIdle()
        composeRule.onNode(hasText(text(MR.strings.display_mode_chapter, "-1")) and inPageWith(sortBy))
            .assertExists()
    }

    @Test
    @Config(qualifiers = "w320dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun episodeSortHeaderKeepsResetVisibleWithALongName() {
        val longName = "A very long title ".repeat(8).take(120)
        val item = episodeWithNumber(1, longName, -1.0)
        setEpisodeSheet(episodes = listOf(item), visibleEpisodes = { listOf(item) })
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)

        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNode(hasText(longName) and inPageWith(sortBy), useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(layouts)
        val layout = layouts.single()
        assertEquals(1, layout.lineCount)
        assertTrue("the long header name is not ellipsized", layout.isLineEllipsized(0))
        val reset = resetOnPage(sortBy).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Reset left ${reset.left}", reset.left >= 0.dp)
        assertTrue("Reset right ${reset.right}", reset.right <= 320.dp)
        assertTrue("Reset top ${reset.top}", reset.top >= 0.dp)
        assertTrue("Reset bottom ${reset.bottom}", reset.bottom <= 891.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun chapterSortHeaderKeepsResetVisibleWithALongName() {
        val longName = "A very long title ".repeat(8).take(120)
        setChapterSheet(
            firstChapter = { ChapterSample(longName, -1.0, 0L) },
        )
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)

        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNode(hasText(longName) and inPageWith(sortBy), useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(layouts)
        val layout = layouts.single()
        assertEquals(1, layout.lineCount)
        assertTrue("the long header name is not ellipsized", layout.isLineEllipsized(0))
        val reset = resetOnPage(sortBy).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Reset left ${reset.left}", reset.left >= 0.dp)
        assertTrue("Reset right ${reset.right}", reset.right <= 320.dp)
        assertTrue("Reset top ${reset.top}", reset.top >= 0.dp)
        assertTrue("Reset bottom ${reset.bottom}", reset.bottom <= 891.dp)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun episodeSortHeaderFollowsTheVisibleList() {
        val first = episode(1, "First")
        val second = episode(2, "Second")
        var visible by mutableStateOf(listOf(first))
        val modes = mutableListOf<Long>()
        setEpisodeSheet(
            episodes = listOf(first, second),
            visibleEpisodes = { visible },
            onSortModeChanged = { modes += it },
        )
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)

        composeRule.onNode(hasText(text(AYMR.strings.display_mode_episode, "1")) and inPageWith(sortBy))
            .assertExists()

        visible = listOf(second)
        composeRule.waitForIdle()
        composeRule.onNode(hasText(text(AYMR.strings.display_mode_episode, "2")) and inPageWith(sortBy))
            .assertExists()
        composeRule.onNode(hasText(text(AYMR.strings.display_mode_episode, "1")) and inPageWith(sortBy))
            .assertDoesNotExist()

        visible = emptyList()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("0") and inPageWith(sortBy)).assertExists()
        composeRule.onNode(hasText(text(AYMR.strings.entry_sheet_no_episodes_to_show)) and inPageWith(sortBy))
            .assertExists()

        word(sortBy, text(AYMR.strings.entry_sheet_sort_source)).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Anime.EPISODE_SORTING_SOURCE), modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun chapterSortHeaderFollowsTheVisibleList() {
        var current by mutableStateOf<ChapterSample?>(ChapterSample("First", 1.0, 0L))
        val modes = mutableListOf<Long>()
        setChapterSheet(firstChapter = { current }, onSortModeChanged = { modes += it })
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)

        composeRule.onNode(hasText(text(MR.strings.display_mode_chapter, "1")) and inPageWith(sortBy))
            .assertExists()

        current = ChapterSample("Second", 2.0, 0L)
        composeRule.waitForIdle()
        composeRule.onNode(hasText(text(MR.strings.display_mode_chapter, "2")) and inPageWith(sortBy))
            .assertExists()
        composeRule.onNode(hasText(text(MR.strings.display_mode_chapter, "1")) and inPageWith(sortBy))
            .assertDoesNotExist()

        current = null
        composeRule.waitForIdle()
        composeRule.onNode(hasText("0") and inPageWith(sortBy)).assertExists()
        composeRule.onNode(hasText(text(AYMR.strings.entry_sheet_no_chapters_to_show)) and inPageWith(sortBy))
            .assertExists()

        word(sortBy, text(AYMR.strings.entry_sheet_sort_source)).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Manga.CHAPTER_SORTING_SOURCE), modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun episodeSortResetIsEnabledOnlyWhenTheSortDiffers() {
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        preferences.sortEpisodeBySourceOrNumber().set(Anime.EPISODE_SORTING_NUMBER)
        preferences.sortEpisodeByAscendingOrDescending().set(Anime.EPISODE_SORT_DESC)
        var current by mutableStateOf(anime.copy(episodeFlags = Anime.EPISODE_SORTING_NUMBER))
        var resets = 0
        setEpisodeSheet(
            anime = { current },
            sortIsDefault = { episodeSortIsDefault(current, preferences) },
            onResetSort = { resets++ },
        )
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)

        resetOnPage(sortBy).assertIsNotEnabled()

        current = anime.copy(episodeFlags = Anime.EPISODE_SORTING_ALPHABET)
        composeRule.waitForIdle()
        resetOnPage(sortBy).assertIsEnabled()

        current = anime.copy(episodeFlags = Anime.EPISODE_SORTING_NUMBER or Anime.EPISODE_SORT_ASC)
        composeRule.waitForIdle()
        resetOnPage(sortBy).assertIsEnabled()

        current = anime.copy(episodeFlags = Anime.EPISODE_SORTING_ALPHABET or Anime.EPISODE_SORT_ASC)
        composeRule.waitForIdle()
        resetOnPage(sortBy).assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(1, resets)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun chapterSortResetIsEnabledOnlyWhenTheSortDiffers() {
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        preferences.sortChapterBySourceOrNumber().set(Manga.CHAPTER_SORTING_NUMBER)
        preferences.sortChapterByAscendingOrDescending().set(Manga.CHAPTER_SORT_DESC)
        var current by mutableStateOf(manga.copy(chapterFlags = Manga.CHAPTER_SORTING_NUMBER))
        var resets = 0
        setChapterSheet(
            manga = { current },
            sortIsDefault = { chapterSortIsDefault(current, preferences) },
            onResetSort = { resets++ },
        )
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)

        resetOnPage(sortBy).assertIsNotEnabled()

        current = manga.copy(chapterFlags = Manga.CHAPTER_SORTING_ALPHABET)
        composeRule.waitForIdle()
        resetOnPage(sortBy).assertIsEnabled()

        current = manga.copy(chapterFlags = Manga.CHAPTER_SORTING_NUMBER or Manga.CHAPTER_SORT_ASC)
        composeRule.waitForIdle()
        resetOnPage(sortBy).assertIsEnabled()

        current = manga.copy(chapterFlags = Manga.CHAPTER_SORTING_ALPHABET or Manga.CHAPTER_SORT_ASC)
        composeRule.waitForIdle()
        resetOnPage(sortBy).assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(1, resets)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun episodeSortIsDefaultFollowsTheSavedDefault() {
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        val current = anime.copy(episodeFlags = Anime.EPISODE_SORTING_NUMBER or Anime.EPISODE_SORT_ASC)
        var result = false
        composeRule.setContent {
            TachiyomiPreviewTheme {
                result = episodeSortIsDefault(current, preferences)
            }
        }
        composeRule.waitForIdle()
        assertEquals(false, result)

        preferences.sortEpisodeBySourceOrNumber().set(Anime.EPISODE_SORTING_NUMBER)
        composeRule.waitForIdle()
        assertEquals(false, result)

        preferences.sortEpisodeByAscendingOrDescending().set(Anime.EPISODE_SORT_ASC)
        composeRule.waitForIdle()
        assertTrue(result)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun chapterSortIsDefaultFollowsTheSavedDefault() {
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        val current = manga.copy(chapterFlags = Manga.CHAPTER_SORTING_NUMBER or Manga.CHAPTER_SORT_ASC)
        var result = false
        composeRule.setContent {
            TachiyomiPreviewTheme {
                result = chapterSortIsDefault(current, preferences)
            }
        }
        composeRule.waitForIdle()
        assertEquals(false, result)

        preferences.sortChapterBySourceOrNumber().set(Manga.CHAPTER_SORTING_NUMBER)
        composeRule.waitForIdle()
        assertEquals(false, result)

        preferences.sortChapterByAscendingOrDescending().set(Manga.CHAPTER_SORT_ASC)
        composeRule.waitForIdle()
        assertTrue(result)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun episodeDisplayExamplesComeFromTheFirstItem() {
        val first = episode(1, "Romance Dawn 1")
        val special = episodeWithNumber(2, "Special", -1.0)
        val blank = episodeWithNumber(3, "", 2.0)
        var current by mutableStateOf<List<EpisodeList.Item>>(listOf(first))
        setEpisodeSheet(episodes = listOf(first), visibleEpisodes = { current })
        openTab(MR.strings.action_display)
        val displayPage = text(AYMR.strings.entry_sheet_name_episodes_by)

        word(displayPage, "Romance Dawn 1").assertExists()
        word(displayPage, text(AYMR.strings.display_mode_episode, "1")).assertExists()

        current = listOf(special)
        composeRule.waitForIdle()
        word(displayPage, "Special").assertExists()
        word(displayPage, text(AYMR.strings.display_mode_episode, "-1")).assertDoesNotExist()

        current = listOf(blank)
        composeRule.waitForIdle()
        word(displayPage, text(AYMR.strings.display_mode_episode, "2")).assertExists()
        assertEquals(
            1,
            word(displayPage, text(MR.strings.show_title)).fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.Text)?.size,
        )

        current = emptyList()
        composeRule.waitForIdle()
        word(displayPage, "Romance Dawn 1").assertDoesNotExist()
        assertEquals(
            1,
            word(displayPage, text(MR.strings.show_title)).fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.Text)?.size,
        )
        assertEquals(
            1,
            word(displayPage, text(AYMR.strings.show_episode_number)).fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.Text)?.size,
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun chapterDisplayExamplesComeFromTheFirstItem() {
        var current by mutableStateOf<ChapterSample?>(ChapterSample("Night camp", 7.0, 0L))
        setChapterSheet(firstChapter = { current })
        openTab(MR.strings.action_display)
        val displayPage = text(AYMR.strings.entry_sheet_name_chapters_by)

        word(displayPage, "Night camp").assertExists()
        word(displayPage, text(MR.strings.display_mode_chapter, "7")).assertExists()

        current = ChapterSample("Special", -1.0, 0L)
        composeRule.waitForIdle()
        word(displayPage, "Special").assertExists()
        word(displayPage, text(MR.strings.display_mode_chapter, "-1")).assertDoesNotExist()

        current = ChapterSample("", 2.0, 0L)
        composeRule.waitForIdle()
        word(displayPage, text(MR.strings.display_mode_chapter, "2")).assertExists()
        assertEquals(
            1,
            word(displayPage, text(MR.strings.show_title)).fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.Text)?.size,
        )

        current = null
        composeRule.waitForIdle()
        word(displayPage, "Night camp").assertDoesNotExist()
        assertEquals(
            1,
            word(displayPage, text(MR.strings.show_title)).fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.Text)?.size,
        )
        assertEquals(
            1,
            word(displayPage, text(MR.strings.show_chapter_number)).fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.Text)?.size,
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun displaySwitchesToggleFromTheNameAndTheSwitch() {
        val previews = mutableListOf<Long>()
        val summaries = mutableListOf<Long>()
        var current by mutableStateOf(anime)
        setEpisodeSheet(
            anime = { current },
            onShowPreviewsEnabled = { previews += it },
            onShowSummariesEnabled = { summaries += it },
        )
        openTab(MR.strings.action_display)
        val displayPage = text(AYMR.strings.entry_sheet_name_episodes_by)
        val thumbnails = composeRule.onNode(
            hasText(text(AYMR.strings.entry_sheet_thumbnails)) and inPageWith(displayPage),
        )
        val summariesRow = composeRule.onNode(
            hasText(text(AYMR.strings.entry_sheet_summaries)) and inPageWith(displayPage),
        )

        fun tapAllSwitches() {
            thumbnails.performTouchInput { click(Offset(20.dp.toPx(), height / 2f)) }
            composeRule.waitForIdle()
            thumbnails.performTouchInput { click(Offset(width - 20.dp.toPx(), height / 2f)) }
            composeRule.waitForIdle()
            summariesRow.performTouchInput { click(Offset(20.dp.toPx(), height / 2f)) }
            composeRule.waitForIdle()
            summariesRow.performTouchInput { click(Offset(width - 20.dp.toPx(), height / 2f)) }
            composeRule.waitForIdle()
        }

        tapAllSwitches()
        current = anime.copy(
            episodeFlags = Anime.EPISODE_SHOW_NOT_PREVIEWS or Anime.EPISODE_SHOW_NOT_SUMMARIES,
        )
        composeRule.waitForIdle()
        tapAllSwitches()

        assertEquals(
            listOf(
                Anime.EPISODE_SHOW_NOT_PREVIEWS,
                Anime.EPISODE_SHOW_NOT_PREVIEWS,
                Anime.EPISODE_SHOW_PREVIEWS,
                Anime.EPISODE_SHOW_PREVIEWS,
            ),
            previews,
        )
        assertEquals(
            listOf(
                Anime.EPISODE_SHOW_NOT_SUMMARIES,
                Anime.EPISODE_SHOW_NOT_SUMMARIES,
                Anime.EPISODE_SHOW_SUMMARIES,
                Anime.EPISODE_SHOW_SUMMARIES,
            ),
            summaries,
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun chapterSampleShowsItsDate() {
        val date = 1_704_542_400_000L
        val expectedDate = UiPreferences.dateFormat("").format(
            LocalDateTime.ofInstant(Instant.ofEpochMilli(date), ZoneId.systemDefault()),
        )
        var sample by mutableStateOf(ChapterSample("Night camp", 7.0, date))
        var current by mutableStateOf(manga.copy(chapterFlags = Manga.CHAPTER_DISPLAY_NAME))
        setChapterSheet(manga = { current }, firstChapter = { sample })
        openTab(MR.strings.action_display)
        val displayPage = text(AYMR.strings.entry_sheet_name_chapters_by)
        fun sampleNode(value: String) = composeRule.onNode(
            hasText(value) and inPageWith(displayPage) and
                SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected),
        )

        val name = sampleNode("Night camp").assertExists().getUnclippedBoundsInRoot()
        val dateNode = sampleNode(expectedDate).assertExists().getUnclippedBoundsInRoot()
        assertTrue("date is not below the name", dateNode.top >= name.bottom)

        current = manga.copy(chapterFlags = Manga.CHAPTER_DISPLAY_NUMBER)
        composeRule.waitForIdle()
        sampleNode("Chapter 7").assertExists()
        sampleNode("Night camp").assertDoesNotExist()

        current = manga.copy(chapterFlags = Manga.CHAPTER_DISPLAY_NAME)
        sample = sample.copy(dateUpload = 0L)
        composeRule.waitForIdle()
        sampleNode("Night camp").assertExists()
        sampleNode(expectedDate).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun newUiEpisodeSheetKeepsTheTabRowInPlaceOnEveryTab() {
        setEpisodeSheet()
        val tabTitle = text(MR.strings.action_filter)
        fun tabTop() = composeRule.onNodeWithText(tabTitle).getUnclippedBoundsInRoot().top
        val footer = composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default))
        val filterTabTop = tabTop()

        for (tab in listOf(MR.strings.action_sort, MR.strings.action_display)) {
            openTab(tab)
            assertEquals(filterTabTop, tabTop())
            footer.assertIsDisplayed()
        }
        val tabTop = composeRule.onNodeWithText(tabTitle).getUnclippedBoundsInRoot().top
        val footerBottom = footer.getUnclippedBoundsInRoot().bottom
        val sheetHeight = footerBottom - (tabTop - 28.dp)
        assertTrue(
            "sheet is $sheetHeight, taller than 78% of the window",
            sheetHeight <= 891.dp * 0.78f + 1.dp,
        )
    }

    @Test
    fun calmRowColorsHaveEnoughContrast() {
        for (isDark in listOf(false, true)) {
            val scheme = TachiyomiColorScheme.getColorScheme(isDark = isDark, isAmoled = false)
            val pairs = listOf(
                "onSurface on surfaceContainer" to (scheme.onSurface to scheme.surfaceContainer),
                "onSurfaceVariant on surfaceContainer" to (scheme.onSurfaceVariant to scheme.surfaceContainer),
                "onSecondaryContainer on secondaryContainer" to
                    (scheme.onSecondaryContainer to scheme.secondaryContainer),
            )
            for ((name, colors) in pairs) {
                val (text, background) = colors
                val ratio = contrastRatio(background, text.compositeOver(background))
                assertTrue("default dark=$isDark $name is $ratio", ratio >= 4.5)
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun sheetRowsAre54DpAndTakeCornerTaps() {
        val item = episode(1, "Romance Dawn 1")
        var current by mutableStateOf(anime.copy(episodeFlags = Anime.EPISODE_SORTING_SOURCE))
        val modes = mutableListOf<Long>()
        val displayModes = mutableListOf<Long>()
        val previews = mutableListOf<Long>()
        setEpisodeSheet(
            anime = { current },
            episodes = listOf(item),
            visibleEpisodes = { listOf(item) },
            onSortModeChanged = {
                modes += it
                current = current.copy(episodeFlags = it)
            },
            onDisplayModeChanged = { displayModes += it },
            onShowPreviewsEnabled = { previews += it },
        )
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        val sortNames = listOf(
            text(AYMR.strings.show_episode_number),
            text(AYMR.strings.entry_sheet_sort_upload_date),
            text(AYMR.strings.entry_sheet_sort_source),
            text(AYMR.strings.entry_sheet_sort_name),
        )
        sortNames.forEach { name ->
            val bounds = word(sortBy, name).getUnclippedBoundsInRoot()
            assertTrue("$name is ${bounds.bottom - bounds.top} high", bounds.bottom - bounds.top >= 54.dp)
        }
        val topsBefore = sortNames.map { word(sortBy, it).getUnclippedBoundsInRoot().top }
        word(sortBy, text(AYMR.strings.entry_sheet_sort_name)).performTouchInput {
            click(Offset(1.dp.toPx(), 1.dp.toPx()))
        }
        composeRule.waitForIdle()
        assertEquals(listOf(Anime.EPISODE_SORTING_ALPHABET), modes)
        val topsAfter = sortNames.map { word(sortBy, it).getUnclippedBoundsInRoot().top }
        assertEquals(topsBefore, topsAfter)

        openTab(MR.strings.action_display)
        val displayPage = text(AYMR.strings.entry_sheet_name_episodes_by)
        val titleHalf = word(displayPage, text(MR.strings.show_title))
        val numberHalf = word(displayPage, text(AYMR.strings.show_episode_number))
        listOf(titleHalf, numberHalf).forEach { half ->
            val bounds = half.getUnclippedBoundsInRoot()
            assertTrue("half is ${bounds.bottom - bounds.top} high", bounds.bottom - bounds.top >= 54.dp)
        }
        numberHalf.performTouchInput { click(Offset(1.dp.toPx(), 1.dp.toPx())) }
        composeRule.waitForIdle()
        assertEquals(listOf(Anime.EPISODE_DISPLAY_NUMBER), displayModes)

        val thumbnails = composeRule.onNode(
            hasText(text(AYMR.strings.entry_sheet_thumbnails)) and inPageWith(displayPage),
        )
        val swBounds = thumbnails.getUnclippedBoundsInRoot()
        assertTrue("switch row is ${swBounds.bottom - swBounds.top} high", swBounds.bottom - swBounds.top >= 54.dp)
        thumbnails.performTouchInput { click(Offset(1.dp.toPx(), 1.dp.toPx())) }
        composeRule.waitForIdle()
        assertEquals(listOf(Anime.EPISODE_SHOW_NOT_PREVIEWS), previews)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun chapterSheetRowsAre54DpAndTakeCornerTaps() {
        val sample = ChapterSample("Night camp", 7.0, 1_704_542_400_000L)
        var current by mutableStateOf(manga.copy(chapterFlags = Manga.CHAPTER_SORTING_SOURCE))
        val modes = mutableListOf<Long>()
        val displayModes = mutableListOf<Long>()
        setChapterSheet(
            manga = { current },
            firstChapter = { sample },
            highestChapterNumber = 7.0,
            onSortModeChanged = {
                modes += it
                current = current.copy(chapterFlags = it)
            },
            onDisplayModeChanged = { displayModes += it },
        )
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        val sortNames = listOf(
            text(MR.strings.show_chapter_number),
            text(AYMR.strings.entry_sheet_sort_upload_date),
            text(AYMR.strings.entry_sheet_sort_source),
            text(AYMR.strings.entry_sheet_sort_name),
        )
        sortNames.forEach { name ->
            val bounds = word(sortBy, name).getUnclippedBoundsInRoot()
            assertTrue("$name is ${bounds.bottom - bounds.top} high", bounds.bottom - bounds.top >= 54.dp)
        }
        val topsBefore = sortNames.map { word(sortBy, it).getUnclippedBoundsInRoot().top }
        word(sortBy, text(AYMR.strings.entry_sheet_sort_name)).performTouchInput {
            click(Offset(1.dp.toPx(), 1.dp.toPx()))
        }
        composeRule.waitForIdle()
        assertEquals(listOf(Manga.CHAPTER_SORTING_ALPHABET), modes)
        val topsAfter = sortNames.map { word(sortBy, it).getUnclippedBoundsInRoot().top }
        assertEquals(topsBefore, topsAfter)

        openTab(MR.strings.action_display)
        val displayPage = text(AYMR.strings.entry_sheet_name_chapters_by)
        val titleHalf = word(displayPage, text(MR.strings.show_title))
        val numberHalf = word(displayPage, text(MR.strings.show_chapter_number))
        listOf(titleHalf, numberHalf).forEach { half ->
            val bounds = half.getUnclippedBoundsInRoot()
            assertTrue("half is ${bounds.bottom - bounds.top} high", bounds.bottom - bounds.top >= 54.dp)
        }
        numberHalf.performTouchInput { click(Offset(1.dp.toPx(), 1.dp.toPx())) }
        composeRule.waitForIdle()
        assertEquals(listOf(Manga.CHAPTER_DISPLAY_NUMBER), displayModes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun episodeNameHalvesAreRadioButtonsInANamedGroup() {
        setEpisodeSheet()
        openTab(MR.strings.action_display)
        val displayPage = text(AYMR.strings.entry_sheet_name_episodes_by)

        composeRule.onNodeWithContentDescription(displayPage).assert(isSelectableGroup())
        composeRule.onAllNodes(
            hasRadioRole() and hasAnyAncestor(hasContentDescription(displayPage)),
        ).assertCountEquals(2)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun chapterNameHalvesAreRadioButtonsInANamedGroup() {
        setChapterSheet()
        openTab(MR.strings.action_display)
        val displayPage = text(AYMR.strings.entry_sheet_name_chapters_by)

        composeRule.onNodeWithContentDescription(displayPage).assert(isSelectableGroup())
        composeRule.onAllNodes(
            hasRadioRole() and hasAnyAncestor(hasContentDescription(displayPage)),
        ).assertCountEquals(2)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun switchRowsAreOneFocusStop() {
        setEpisodeSheet()
        openTab(MR.strings.action_display)
        val displayPage = text(AYMR.strings.entry_sheet_name_episodes_by)

        for (label in listOf(
            text(AYMR.strings.entry_sheet_thumbnails),
            text(AYMR.strings.entry_sheet_summaries),
        )) {
            val row = composeRule.onNode(hasText(label) and inPageWith(displayPage))
            row.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            val bounds = row.fetchSemanticsNode().boundsInRoot
            val clickableNodes = composeRule.onAllNodes(
                SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().filter { node ->
                node.boundsInRoot.left >= bounds.left - 1f &&
                    node.boundsInRoot.right <= bounds.right + 1f &&
                    node.boundsInRoot.top >= bounds.top - 1f &&
                    node.boundsInRoot.bottom <= bounds.bottom + 1f
            }
            assertEquals("$label clickable nodes", 1, clickableNodes.size)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun episodeSortRowTellsScreenReadersItReverses() = checkChosenSortRowReverses(EntryKind.EPISODE)

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun chapterSortRowTellsScreenReadersItReverses() = checkChosenSortRowReverses(EntryKind.CHAPTER)

    private fun checkChosenSortRowReverses(kind: EntryKind) {
        val manager = context.getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setEnabled(true)
        var provider: AccessibilityNodeProvider? = null
        val modes = mutableListOf<EntrySortKind>()
        composeRule.setContent {
            TachiyomiPreviewTheme {
                provider = LocalView.current.accessibilityNodeProvider
                Column {
                    EntrySortPage(
                        kind = kind,
                        sortKind = EntrySortKind.SOURCE,
                        sortDescending = true,
                        highestNumber = 3.0,
                        firstName = "Episode 3",
                        firstNumber = 3.0,
                        isDefault = false,
                        onReset = {},
                        onSelect = { modes += it },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        val node = word(sortBy, text(AYMR.strings.entry_sheet_sort_source)).fetchSemanticsNode()
        val info = provider?.createAccessibilityNodeInfo(node.id)
        assertTrue("no accessibility node", info != null)
        val click = info!!.actionList.singleOrNull { it.id == AccessibilityNodeInfo.ACTION_CLICK }
        assertEquals(text(AYMR.strings.entry_sheet_reverse_order), click?.label)
        provider?.performAction(node.id, AccessibilityNodeInfo.ACTION_CLICK, null)
        composeRule.waitForIdle()
        assertEquals(listOf(EntrySortKind.SOURCE), modes)
        composeRule.onAllNodes(
            hasRadioRole() and hasAnyAncestor(hasContentDescription(sortBy)),
        ).assertCountEquals(0)
    }

    private fun textLayoutsInPage(marker: String): List<Pair<String, TextLayoutResult>> =
        composeRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult) and inPageWith(marker),
            useUnmergedTree = true,
        ).fetchSemanticsNodes().mapNotNull { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
            val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
            results.singleOrNull()?.let { text to it }
        }

    private fun assertNoTextIsCut(
        marker: String,
        ellipsisByDesign: Set<String> = setOf("Romance Dawn 1", "Night camp", "Chapter 7", "Episode 1"),
    ) {
        for ((text, layout) in textLayoutsInPage(marker)) {
            if (text !in ellipsisByDesign) {
                assertTrue("'$text' is ellipsized", !layout.isLineEllipsized(layout.lineCount - 1))
            }
            for (line in 0 until layout.lineCount) {
                // The paragraph reports the offered width, so centered text does not start at 0.
                val lineWidth = layout.getLineRight(line) - layout.getLineLeft(line)
                assertTrue("'$text' line $line is cut", lineWidth <= layout.size.width + 0.5f)
            }
            assertTrue(
                "'$text' is cut at the bottom",
                layout.getLineBottom(layout.lineCount - 1) <= layout.size.height + 0.5f,
            )
        }
    }

    private fun noLineEndsInsideAWord(marker: String) {
        for ((text, layout) in textLayoutsInPage(marker)) {
            for (line in 0 until layout.lineCount - 1) {
                if (layout.isLineEllipsized(line)) continue
                val end = layout.getLineEnd(line, visibleEnd = true)
                if (end in 1 until text.length) {
                    val before = text[end - 1]
                    val after = text[end]
                    assertTrue(
                        "'$text' breaks between '$before' and '$after'",
                        !(before.isLetterOrDigit() && after.isLetterOrDigit()),
                    )
                }
            }
        }
    }

    private fun checkEpisodeSortAndDisplayText(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        val item = episode(1, "Romance Dawn 1")
        setEpisodeSheet(
            episodes = listOf(item, episode(2, "Night camp")),
            visibleEpisodes = { listOf(item) },
        )
        openTab(MR.strings.action_sort)
        assertNoTextIsCut(text(AYMR.strings.entry_sheet_sort_by))
        noLineEndsInsideAWord(text(AYMR.strings.entry_sheet_sort_by))
        openTab(MR.strings.action_display)
        val displayPage = text(AYMR.strings.entry_sheet_name_episodes_by)
        assertNoTextIsCut(displayPage)
        noLineEndsInsideAWord(displayPage)
        val firstHalf = word(displayPage, text(MR.strings.show_title)).getUnclippedBoundsInRoot()
        val secondHalf = word(displayPage, text(AYMR.strings.show_episode_number)).getUnclippedBoundsInRoot()
        if (fontScale >= 1.3f) {
            assertTrue("halves are not stacked at $fontScale", secondHalf.top >= firstHalf.bottom)
        } else {
            assertEquals(firstHalf.top.value, secondHalf.top.value, 1f)
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun sortAndDisplayTextIsNotCutAt100On320() = checkEpisodeSortAndDisplayText(1.0f)

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun sortAndDisplayTextIsNotCutAt100On411() = checkEpisodeSortAndDisplayText(1.0f)

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun sortAndDisplayTextIsNotCutAt130On411() = checkEpisodeSortAndDisplayText(1.3f)

    @Test
    @Config(qualifiers = "w320dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun sortAndDisplayTextIsNotCutAt200On320() = checkEpisodeSortAndDisplayText(2.0f)

    private fun checkChapterSortAndDisplayText(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        setChapterSheet(firstChapter = { ChapterSample("Night camp", 7.0, 1_704_542_400_000L) })
        openTab(MR.strings.action_sort)
        assertNoTextIsCut(text(AYMR.strings.entry_sheet_sort_by))
        noLineEndsInsideAWord(text(AYMR.strings.entry_sheet_sort_by))
        openTab(MR.strings.action_display)
        val displayPage = text(AYMR.strings.entry_sheet_name_chapters_by)
        assertNoTextIsCut(displayPage)
        noLineEndsInsideAWord(displayPage)
        val firstHalf = word(displayPage, text(MR.strings.show_title)).getUnclippedBoundsInRoot()
        val secondHalf = word(displayPage, text(MR.strings.show_chapter_number)).getUnclippedBoundsInRoot()
        if (fontScale >= 1.3f) {
            assertTrue("halves are not stacked at $fontScale", secondHalf.top >= firstHalf.bottom)
        } else {
            assertEquals(firstHalf.top.value, secondHalf.top.value, 1f)
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun chapterSortAndDisplayTextIsNotCutAt100On320() = checkChapterSortAndDisplayText(1.0f)

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun chapterSortAndDisplayTextIsNotCutAt100On411() = checkChapterSortAndDisplayText(1.0f)

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun chapterSortAndDisplayTextIsNotCutAt130On411() = checkChapterSortAndDisplayText(1.3f)

    @Test
    @Config(qualifiers = "w320dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun chapterSortAndDisplayTextIsNotCutAt200On320() = checkChapterSortAndDisplayText(2.0f)

    @Test
    @Config(qualifiers = "w320dp-h891dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun germanSortRowFitsAt320Dp() {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Column {
                    SortChoiceList(
                        label = "Sortieren nach",
                        choices = listOf(
                            SortChoice(
                                value = 0,
                                name = "Hochladedatum",
                                icon = Icons.Outlined.Tag,
                                ascendingText = "Neueste zuerst",
                                descendingText = "Älteste zuerst",
                                actionLabel = "reverse the order",
                                reversible = false,
                            ),
                        ),
                        selected = 0,
                        descending = false,
                        onSelect = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        for (textValue in listOf("Hochladedatum", "Neueste zuerst")) {
            val results = mutableListOf<TextLayoutResult>()
            composeRule.onNode(hasText(textValue), useUnmergedTree = true)
                .fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult]
                .action
                ?.invoke(results)
            val layout = results.single()
            assertEquals("$textValue lines", 1, layout.lineCount)
            assertTrue("$textValue is ellipsized", !layout.isLineEllipsized(0))
            assertTrue("$textValue is cut", layout.getLineRight(0) <= layout.size.width + 0.5f)
            val bounds = composeRule.onNode(hasText(textValue), useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
            assertTrue("$textValue leaves the sheet", bounds.left >= 0.dp && bounds.right <= 320.dp)
        }
        val name = composeRule.onNode(hasText("Hochladedatum"), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val order = composeRule.onNode(hasText("Neueste zuerst"), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val pill = composeRule.onNode(hasText("Hochladedatum") and hasClickAction())
            .getUnclippedBoundsInRoot()
        assertTrue("order is not below the name", order.top >= name.bottom)
        assertTrue("order leaves the pill", order.bottom <= pill.bottom && order.right <= pill.right)
    }

    @Test
    @Config(qualifiers = "w320dp-h891dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun germanSortRowWrapsALongOrderAtLargeText() {
        RuntimeEnvironment.setFontScale(2.0f)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Column {
                    SortChoiceList(
                        label = "Sortieren nach",
                        choices = listOf(
                            SortChoice(
                                value = 0,
                                name = "Hochladedatum",
                                icon = Icons.Outlined.Tag,
                                ascendingText = "Neueste zuerst und älteste zuletzt",
                                descendingText = "Älteste zuerst",
                                actionLabel = "reverse the order",
                                reversible = false,
                            ),
                        ),
                        selected = 0,
                        descending = false,
                        onSelect = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNode(hasText("Neueste zuerst und älteste zuletzt"), useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        val layout = results.single()
        assertTrue("order did not wrap: ${layout.lineCount}", layout.lineCount > 1)
        assertTrue("order is ellipsized", !layout.isLineEllipsized(layout.lineCount - 1))
        for (line in 0 until layout.lineCount) {
            assertTrue("order line $line is cut", layout.getLineRight(line) <= layout.size.width + 0.5f)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun focusOutlineIsPrimary() {
        lateinit var inputModeManager: InputModeManager
        var primaryArgb = 0
        composeRule.setContent {
            TachiyomiPreviewTheme {
                inputModeManager = LocalInputModeManager.current
                primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
                Column {
                    SortChoiceList(
                        label = "Sort by",
                        choices = listOf(
                            SortChoice(
                                value = 0,
                                name = "Upload date",
                                icon = Icons.Outlined.Tag,
                                ascendingText = "Oldest first",
                                descendingText = "Newest first",
                                actionLabel = "reverse the order",
                                reversible = false,
                            ),
                        ),
                        selected = -1,
                        descending = false,
                        onSelect = {},
                    )
                    SheetChoiceRow(
                        icon = null,
                        text = SheetRowText("Source title"),
                        chosen = false,
                        otherTexts = emptyList(),
                        actionLabel = null,
                        onClick = {},
                    )
                    SheetToggleRow(
                        icon = null,
                        name = "Thumbnails",
                        checked = true,
                        onToggle = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }

        val controls = listOf(
            "sort row" to composeRule.onNode(hasText("Upload date") and hasClickAction()),
            "name row" to composeRule.onNode(hasText("Source title") and hasClickAction()),
            "switch row" to composeRule.onNode(hasText("Thumbnails") and hasClickAction()),
        )
        for ((name, node) in controls) {
            node.requestFocus()
            composeRule.waitForIdle()
            node.assertIsFocused()
            val pixels = node.captureToImage().toPixelMap()
            assertEquals("$name outline", primaryArgb, pixels[pixels.width / 2, 1].toArgb())
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun sortRowMirrorsInRtl() {
        var rtl by mutableStateOf(false)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    Column {
                        Box(Modifier.width(411.dp).testTag("row")) {
                            SortChoiceList(
                                label = "Sort by",
                                choices = listOf(
                                    SortChoice(
                                        value = 0,
                                        name = "Source order",
                                        icon = Icons.Outlined.Tag,
                                        ascendingText = "First to last",
                                        descendingText = "Last to first",
                                        actionLabel = "reverse the order",
                                        reversible = false,
                                    ),
                                ),
                                selected = 0,
                                descending = false,
                                onSelect = {},
                            )
                        }
                        Box(Modifier.width(411.dp).testTag("switchRow")) {
                            SheetToggleRow(
                                icon = null,
                                name = "Thumbnails",
                                checked = true,
                                onToggle = {},
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        fun textBounds(value: String) =
            composeRule.onNode(hasText(value), useUnmergedTree = true).getUnclippedBoundsInRoot()
        val row = composeRule.onNodeWithTag("row").getUnclippedBoundsInRoot()
        val ltrName = textBounds("Source order")
        val ltrOrder = textBounds("First to last")
        val switchRow = composeRule.onNodeWithTag("switchRow").getUnclippedBoundsInRoot()
        val ltrSwitchName = textBounds("Thumbnails")
        val ltrSwitchLeft = ltrSwitchName.left - switchRow.left
        val ltrSwitchRight = switchRow.right - ltrSwitchName.right

        rtl = true
        composeRule.waitForIdle()
        val rtlRow = composeRule.onNodeWithTag("row").getUnclippedBoundsInRoot()
        val rtlName = textBounds("Source order")
        val rtlOrder = textBounds("First to last")
        val rtlSwitchRow = composeRule.onNodeWithTag("switchRow").getUnclippedBoundsInRoot()
        val rtlSwitchName = textBounds("Thumbnails")

        assertEquals((ltrName.left - row.left).value, (rtlRow.right - rtlName.right).value, 1f)
        assertEquals((ltrOrder.left - row.left).value, (rtlRow.right - rtlOrder.right).value, 1f)
        assertTrue("name is above the order in LTR", ltrName.top < ltrOrder.top)
        assertTrue("name is above the order in RTL", rtlName.top < rtlOrder.top)
        assertEquals(ltrSwitchLeft.value, (rtlSwitchRow.right - rtlSwitchName.right).value, 1f)
        assertEquals(ltrSwitchRight.value, (rtlSwitchName.left - rtlSwitchRow.left).value, 1f)
    }

    private fun inVerticalScroll() =
        hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))

    private fun assertFixedFooter(headerLine: String, lastRow: String) {
        val tabTitle = text(MR.strings.action_filter)
        for (tab in listOf(MR.strings.action_filter, MR.strings.action_sort, MR.strings.action_display)) {
            openTab(tab)
            composeRule.onNodeWithText(setAsDefaultWord).assertIsDisplayed().assert(inVerticalScroll().not())
        }
        openTab(MR.strings.action_filter)
        val before = listOf(tabTitle, setAsDefaultWord).map { top(it) }
        val header = top(headerLine)

        composeRule.onNodeWithContentDescription(lastRow).performScrollTo()
        composeRule.waitForIdle()

        assertTrue("the page scrolled", top(headerLine) < header)
        assertEquals(before, listOf(tabTitle, setAsDefaultWord).map { top(it) })
    }

    private fun assertScrollingFooter(headerLine: String) {
        for (tab in listOf(MR.strings.action_filter, MR.strings.action_sort, MR.strings.action_display)) {
            openTab(tab)
            val footers = composeRule.onAllNodesWithText(setAsDefaultWord)
            assertTrue(footers.fetchSemanticsNodes().isNotEmpty())
            footers.assertAll(inVerticalScroll())
        }
        openTab(MR.strings.action_filter)
        val tabTop = top(text(MR.strings.action_filter))
        val header = top(headerLine)

        composeRule.onAllNodesWithText(setAsDefaultWord).onFirst().performScrollTo().assertIsDisplayed()
        composeRule.waitForIdle()

        assertTrue("the header scrolled away", top(headerLine) < header)
        assertEquals(tabTop, top(text(MR.strings.action_filter)))
    }

    private fun setEpisodeSheetAt(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        var actual = 0f
        setEpisodeSheet(
            anime = { anime.copy(episodeFlags = 0L) },
            onFontScale = { actual = it },
        )
        assertEquals(fontScale, actual, 0.001f)
    }

    private fun setChapterSheetAt(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        var actual = 0f
        setChapterSheet(
            manga = { manga.copy(chapterFlags = 0L) },
            onFontScale = { actual = it },
        )
        assertEquals(fontScale, actual, 0.001f)
    }

    @Test
    @Config(qualifiers = "w411dp-h500dp")
    fun `episodeFooterIsFixedBelowLargeText`() {
        setEpisodeSheetAt(1.4f)
        assertFixedFooter("of 0 episodes", lastRow = text(AYMR.strings.filler))
    }

    @Test
    @Config(qualifiers = "w411dp-h500dp")
    fun `chapterFooterIsFixedBelowLargeText`() {
        setChapterSheetAt(1.4f)
        assertFixedFooter("of 0 chapters", lastRow = bookmarkedRow)
    }

    @Test
    @Config(qualifiers = "w411dp-h500dp")
    fun `episodeFooterScrollsWithEachPageFromLargeText`() {
        setEpisodeSheetAt(1.5f)
        assertScrollingFooter("of 0 episodes")
    }

    @Test
    @Config(qualifiers = "w411dp-h500dp")
    fun `chapterFooterScrollsWithEachPageFromLargeText`() {
        setChapterSheetAt(1.5f)
        assertScrollingFooter("of 0 chapters")
    }

    private fun season(
        id: Long,
        number: Double = id.toDouble(),
        title: String = "Last Train $id",
        seen: Long = 0L,
        bookmarks: Long = 0L,
        fillers: Long = 0L,
        completed: Boolean = false,
        downloads: Long = 0L,
    ) = AnimeSeasonItem(
        seasonAnime = SeasonAnime(
            anime = Anime.create().copy(
                id = 100L + id,
                title = title,
                seasonNumber = number,
                status = if (completed) SAnime.COMPLETED.toLong() else 0L,
            ),
            totalCount = 2L,
            seenCount = seen,
            bookmarkCount = bookmarks,
            fillermarkCount = fillers,
            latestUpload = 0L,
            fetchedAt = 0L,
            lastSeen = 0L,
        ),
        downloadCount = downloads,
    )

    private fun seasonAnime(flags: Long = 0L) = anime.copy(seasonFlags = flags)

    private val startedRow get() = text(MR.strings.label_started)
    private val completedRow get() = text(MR.strings.completed)
    private val fillerRow get() = text(AYMR.strings.filler)

    private fun seasonPairNames() = listOf(
        unseenRow to seenHalf,
        downloadedRow to notDownloadedHalf,
        startedRow to text(AYMR.strings.entry_sheet_not_started),
        completedRow to text(AYMR.strings.entry_sheet_not_completed),
        bookmarkedRow to notBookmarkedHalf,
        fillerRow to text(AYMR.strings.entry_sheet_no_filler),
    )

    private fun seasonSortNames() = listOf(
        text(AYMR.strings.show_season_number),
        text(AYMR.strings.entry_sheet_sort_upload_date),
        text(AYMR.strings.entry_sheet_sort_source),
        text(AYMR.strings.entry_sheet_sort_name),
        text(AYMR.strings.action_display_unseen_badge),
        text(AYMR.strings.action_sort_last_seen),
        text(AYMR.strings.action_sort_episode_fetch_date),
    )

    private val seasonSortModes = listOf(
        Anime.SEASON_SORT_SEASON,
        Anime.SEASON_SORT_UPLOAD,
        Anime.SEASON_SORT_SOURCE,
        Anime.SEASON_SORT_ALPHABET,
        Anime.SEASON_SORT_COUNT,
        Anime.SEASON_SORT_LAST_SEEN,
        Anime.SEASON_SORT_FETCHED,
    )

    private fun seasonBadgeNames() = listOf(
        downloadedRow,
        unseenRow,
        text(MR.strings.action_display_local_badge),
        text(MR.strings.action_display_language_badge),
        text(AYMR.strings.entry_sheet_continue_button),
    )

    private val seasonBadgeFlags = listOf(
        Anime.SEASON_OVERLAY_DOWNLOADED_MASK,
        Anime.SEASON_OVERLAY_UNSEEN_MASK,
        Anime.SEASON_OVERLAY_LOCAL_MASK,
        Anime.SEASON_OVERLAY_LANG_MASK,
        Anime.SEASON_OVERLAY_CONT_MASK,
    )

    private fun switchRow(name: String) = composeRule.onNode(
        hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch),
    )

    private fun gridFlags(mode: SeasonDisplayMode) =
        SeasonDisplayMode.toLong(mode) shl Anime.SEASON_GRID_DISPLAY_MODE_BIT_OFFSET

    private fun seasonCount(res: PluralsResource, total: Int) =
        context.pluralStringResource(res, total, "$total")

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonHeaderShowsTheShownCount`() {
        val seasons = listOf(season(1), season(2), season(3))
        setSeasonSheet(anime = { seasonAnime() }, seasons = seasons, visibleSeasons = { seasons.take(1) })

        composeRule.onNodeWithText(seasonCount(AYMR.plurals.entry_sheet_of_seasons, 3)).assert(hasText("1"))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonPairsShowTheirCounts`() {
        val seasons = listOf(
            season(1, seen = 2L, completed = true, downloads = 1L, bookmarks = 1L, fillers = 1L),
            season(2, seen = 1L, downloads = 1L, bookmarks = 1L, fillers = 1L),
            season(3, seen = 1L, bookmarks = 1L, fillers = 1L),
            season(4, bookmarks = 1L, fillers = 1L),
            season(5, fillers = 1L),
            season(6),
            season(7),
        )
        setSeasonSheet(anime = { seasonAnime() }, seasons = seasons)

        val counts = listOf("6" to "1", "2" to "5", "3" to "4", "1" to "6", "4" to "3", "5" to "2")
        seasonPairNames().zip(counts).forEach { (names, count) ->
            half(names.first, names.first).assert(hasText(count.first))
            half(names.first, names.second).assert(hasText(count.second))
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonPairSendsTheNewState`() {
        val changes = List(6) { mutableListOf<TriState>() }
        var current by mutableStateOf(seasonAnime())
        setSeasonSheet(
            anime = { current },
            onUnseenFilterChanged = { changes[0] += it },
            onDownloadFilterChanged = { changes[1] += it },
            onStartedFilterChanged = { changes[2] += it },
            onCompletedFilterChanged = { changes[3] += it },
            onBookmarkedFilterChanged = { changes[4] += it },
            onFillermarkedFilterChanged = { changes[5] += it },
        )
        val firstFlags = listOf(
            Anime.SEASON_SHOW_UNSEEN,
            Anime.SEASON_SHOW_DOWNLOADED,
            Anime.SEASON_SHOW_STARTED,
            Anime.SEASON_SHOW_COMPLETED,
            Anime.SEASON_SHOW_BOOKMARKED,
            Anime.SEASON_SHOW_FILLERMARKED,
        )

        seasonPairNames().forEachIndexed { index, (first, second) ->
            current = seasonAnime()
            composeRule.waitForIdle()
            half(first, first).performScrollTo().performClick()

            current = seasonAnime(firstFlags[index])
            composeRule.waitForIdle()
            half(first, second).performScrollTo().performClick()
            half(first, first).performScrollTo().performClick()
            composeRule.waitForIdle()

            assertEquals(
                "pair $first",
                listOf(TriState.ENABLED_IS, TriState.ENABLED_NOT, TriState.DISABLED),
                changes[index].toList(),
            )
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonDownloadedOnlyLocksThePair`() {
        setDownloadedOnly(true)
        val changes = mutableListOf<TriState>()
        setSeasonSheet(anime = { seasonAnime() }, onDownloadFilterChanged = { changes += it })

        composeRule.onNodeWithText("1").assertExists()
        half(downloadedRow, downloadedRow).assertIsSelected().assertIsNotEnabled().performClick()
        half(downloadedRow, notDownloadedHalf).assertIsNotEnabled().performClick()
        resetOnPage(bookmarkedRow).assertIsNotEnabled()

        assertEquals(emptyList<TriState>(), changes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonFilterResetKeepsDownloadedWhenLocked`() {
        setDownloadedOnly(true)
        val resets = mutableListOf<Boolean>()
        var instance by mutableStateOf(0)
        setSeasonSheet(
            anime = { seasonAnime(Anime.SEASON_SHOW_UNSEEN) },
            onResetFilters = { resets += it },
            instance = { instance },
        )
        resetOnPage(bookmarkedRow).performClick()

        setDownloadedOnly(false)
        instance = 1
        composeRule.waitForIdle()
        resetOnPage(bookmarkedRow).performClick()

        assertEquals(listOf(true, false), resets)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonSortRowsShowTheirOrderWords`() {
        var current by mutableStateOf(seasonAnime())
        setSeasonSheet(anime = { current }, seasons = listOf(season(1, number = 1100.0)))
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        val names = seasonSortNames()
        val tops = names.map { word(sortBy, it).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
        val newest = text(AYMR.strings.entry_sheet_newest_first)
        val oldest = text(AYMR.strings.entry_sheet_oldest_first)
        val words = listOf(
            text(AYMR.strings.entry_sheet_number_descending, "1,100") to
                text(AYMR.strings.entry_sheet_number_ascending, "1,100"),
            newest to oldest,
            text(AYMR.strings.entry_sheet_last_to_first) to text(AYMR.strings.entry_sheet_first_to_last),
            text(AYMR.strings.entry_sheet_z_to_a) to text(AYMR.strings.entry_sheet_a_to_z),
            text(AYMR.strings.entry_sheet_most_first) to text(AYMR.strings.entry_sheet_fewest_first),
            newest to oldest,
            newest to oldest,
        )

        names.forEachIndexed { index, name ->
            current = seasonAnime(seasonSortModes[index] or Anime.SEASON_SORT_DESC)
            composeRule.waitForIdle()
            word(sortBy, name).assert(hasText(words[index].first))

            current = seasonAnime(seasonSortModes[index] or Anime.SEASON_SORT_ASC)
            composeRule.waitForIdle()
            word(sortBy, name).assert(hasText(words[index].second))
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonSortRowSendsItsModeOnce`() {
        val modes = mutableListOf<Long>()
        setSeasonSheet(anime = { seasonAnime() }, onSortModeChanged = { modes += it })
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)

        seasonSortNames().forEach {
            word(sortBy, it).performScrollTo().performClick()
            composeRule.waitForIdle()
        }

        assertEquals(seasonSortModes, modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonSortHeaderNamesTheFirstSeason`() {
        val numbered = season(1, number = 1100.0, title = "Big One")
        val special = season(2, number = -1.0, title = "Special")
        var visible by mutableStateOf(listOf(numbered, special))
        setSeasonSheet(anime = { seasonAnime() }, seasons = listOf(numbered, special), visibleSeasons = { visible })
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        fun onPage(value: String) = composeRule.onNode(hasText(value) and inPageWith(sortBy))

        onPage(text(AYMR.strings.display_mode_season, "1,100"))
            .assert(hasText(text(AYMR.strings.entry_sheet_first_in_list)))

        visible = listOf(special)
        composeRule.waitForIdle()
        onPage("Special").assert(hasText(text(AYMR.strings.entry_sheet_first_in_list)))

        visible = emptyList()
        composeRule.waitForIdle()
        onPage("0").assert(hasText(text(AYMR.strings.entry_sheet_no_seasons_to_show)))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonSortResetFollowsTheDefault`() {
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        preferences.sortSeasonBySourceOrNumber().set(Anime.SEASON_SORT_SEASON)
        preferences.sortSeasonByAscendingOrDescending().set(Anime.SEASON_SORT_DESC)
        var current by mutableStateOf(seasonAnime(Anime.SEASON_SORT_SEASON))
        var resets = 0
        setSeasonSheet(
            anime = { current },
            sortIsDefault = { seasonSortIsDefault(current, preferences) },
            onResetSort = { resets++ },
        )
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)

        resetOnPage(sortBy).assertIsNotEnabled()

        current = seasonAnime(Anime.SEASON_SORT_ALPHABET)
        composeRule.waitForIdle()
        resetOnPage(sortBy).assertIsEnabled()

        current = seasonAnime(Anime.SEASON_SORT_SEASON or Anime.SEASON_SORT_ASC)
        composeRule.waitForIdle()
        resetOnPage(sortBy).assertIsEnabled()

        current = seasonAnime(Anime.SEASON_SORT_ALPHABET or Anime.SEASON_SORT_ASC)
        composeRule.waitForIdle()
        resetOnPage(sortBy).assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(1, resets)

        preferences.sortSeasonBySourceOrNumber().set(Anime.SEASON_SORT_ALPHABET)
        preferences.sortSeasonByAscendingOrDescending().set(Anime.SEASON_SORT_ASC)
        composeRule.waitForIdle()
        resetOnPage(sortBy).assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonTilesMapToTheModes`() {
        val sent = mutableListOf<SeasonDisplayMode>()
        var current by mutableStateOf(seasonAnime())
        setSeasonSheet(anime = { current }, onDisplayGridModeChanged = { sent += it })
        openTab(MR.strings.action_display)
        val group = text(MR.strings.action_display_mode)
        val tiles = listOf(
            text(AYMR.strings.entry_sheet_layout_compact) to SeasonDisplayMode.CompactGrid,
            text(AYMR.strings.entry_sheet_layout_comfortable) to SeasonDisplayMode.ComfortableGrid,
            text(AYMR.strings.entry_sheet_layout_cover_only) to SeasonDisplayMode.CoverOnlyGrid,
            text(MR.strings.action_display_list) to SeasonDisplayMode.List,
        )

        for ((name, mode) in tiles) {
            current = seasonAnime(gridFlags(mode))
            composeRule.waitForIdle()
            word(group, name).performScrollTo().assertIsSelected().performClick()
            assertEquals("chosen $name", emptyList<SeasonDisplayMode>(), sent)
            for ((otherName, otherMode) in tiles.filter { it.second != mode }) {
                word(group, otherName).performScrollTo().assertIsNotSelected().performClick()
                assertEquals(listOf(otherMode), sent)
                sent.clear()
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonSliderNamesTheMode`() {
        val sizes = mutableListOf<Int>()
        var current by mutableStateOf(seasonAnime())
        setSeasonSheet(anime = { current }, onDisplayGridSizeChanged = { sizes += it })
        openTab(MR.strings.action_display)
        val columns = text(MR.strings.pref_library_columns)
        val rows = text(AYMR.strings.pref_library_rows)
        fun slider(label: String) = composeRule.onNode(
            hasContentDescription(label) and SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress),
        )

        slider(columns).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text(MR.strings.label_auto)),
        )
        composeRule.onNodeWithText(text(MR.strings.label_auto)).assertExists()

        current = seasonAnime(
            gridFlags(SeasonDisplayMode.List) or (4L shl Anime.SEASON_GRID_DISPLAY_SIZE_BIT_OFFSET),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText(columns).assertDoesNotExist()
        slider(rows).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "4"))
        slider(rows).performSemanticsAction(SemanticsActions.SetProgress) { it(7f) }
        composeRule.waitForIdle()

        assertEquals(listOf(7), sizes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonSwitchRowsToggle`() {
        val changes = List(5) { mutableListOf<Boolean>() }
        var current by mutableStateOf(seasonAnime())
        setSeasonSheet(
            anime = { current },
            onOverlayDownloadedChanged = { changes[0] += it },
            onOverlayUnseenChanged = { changes[1] += it },
            onOverlayLocalChanged = { changes[2] += it },
            onOverlayLangChanged = { changes[3] += it },
            onOverlayContinueChanged = { changes[4] += it },
        )
        openTab(MR.strings.action_display)

        seasonBadgeNames().forEachIndexed { index, name ->
            for (on in listOf(false, true)) {
                current = seasonAnime(if (on) seasonBadgeFlags[index] else 0L)
                composeRule.waitForIdle()
                switchRow(name).performScrollTo().assert(
                    SemanticsMatcher.expectValue(
                        SemanticsProperties.ToggleableState,
                        ToggleableState(on),
                    ),
                )
                switchRow(name).performTouchInput { click(Offset(20f, centerY)) }
                switchRow(name).performTouchInput { click(Offset(width - 20f, centerY)) }
                composeRule.waitForIdle()
            }

            assertEquals("row $name", listOf(true, true, false, false), changes[index].toList())
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonCardShowsTheChosenBadges`() {
        var current by mutableStateOf(seasonAnime())
        setSeasonSheet(anime = { current })
        openTab(MR.strings.action_display)
        val page = text(AYMR.strings.entry_sheet_name_seasons_by)
        fun mark(name: String) = composeRule.onNode(
            hasContentDescription(name) and inPageWith(page),
            useUnmergedTree = true,
        )
        seasonBadgeNames().forEach { mark(it).assertDoesNotExist() }
        composeRule.onNodeWithText("3").assertDoesNotExist()
        composeRule.onNodeWithText("12").assertDoesNotExist()

        seasonBadgeNames().forEachIndexed { index, name ->
            current = seasonAnime(seasonBadgeFlags[index])
            composeRule.waitForIdle()
            mark(name).assertExists()
            seasonBadgeNames().filter { it != name }.forEach { mark(it).assertDoesNotExist() }
        }

        current = seasonAnime(seasonBadgeFlags.reduce(Long::or))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("3", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("12", useUnmergedTree = true).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonNameHalvesShowExamples`() {
        val numbered = season(1, number = 2.0, title = "Last Train II")
        val special = season(2, number = -1.0, title = "Special")
        var visible by mutableStateOf(listOf(numbered))
        setSeasonSheet(anime = { seasonAnime() }, seasons = listOf(numbered, special), visibleSeasons = { visible })
        openTab(MR.strings.action_display)
        val group = text(AYMR.strings.entry_sheet_name_seasons_by)
        val titleName = text(MR.strings.show_title)
        val numberName = text(AYMR.strings.show_season_number)

        word(group, titleName).assertTextEquals(titleName, "Last Train II")
        word(group, numberName).assertTextEquals(numberName, text(AYMR.strings.display_mode_season, "2"))

        visible = listOf(special)
        composeRule.waitForIdle()
        word(group, titleName).assertTextEquals(titleName, "Special")
        word(group, numberName).assertTextEquals(numberName)

        visible = emptyList()
        composeRule.waitForIdle()
        word(group, titleName).assertTextEquals(titleName)
        word(group, numberName).assertTextEquals(numberName)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonNameHalfSavesItsMode`() {
        val modes = mutableListOf<Long>()
        var current by mutableStateOf(seasonAnime())
        setSeasonSheet(anime = { current }, onDisplayModeChanged = { modes += it })
        openTab(MR.strings.action_display)
        val group = text(AYMR.strings.entry_sheet_name_seasons_by)
        val titleName = text(MR.strings.show_title)
        val numberName = text(AYMR.strings.show_season_number)

        word(group, titleName).performScrollTo().performClick()
        word(group, numberName).performScrollTo().performClick()
        assertEquals(listOf(Anime.SEASON_DISPLAY_MODE_NUMBER), modes)

        current = seasonAnime(Anime.SEASON_DISPLAY_MODE_NUMBER)
        composeRule.waitForIdle()
        word(group, numberName).performScrollTo().performClick()
        word(group, titleName).performScrollTo().performClick()

        assertEquals(listOf(Anime.SEASON_DISPLAY_MODE_NUMBER, Anime.SEASON_DISPLAY_MODE_SOURCE), modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonSetAsDefaultWritesOnlyOnConfirm`() {
        val saved = mutableListOf<Boolean>()
        setSeasonSheet(onSetAsDefault = { saved += it })
        val box = text(AYMR.strings.also_set_episode_settings_for_library)

        openSetAsDefault()
        composeRule.onNodeWithText(box).performClick()
        composeRule.onNodeWithText(text(MR.strings.action_cancel)).performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<Boolean>(), saved)

        openSetAsDefault()
        composeRule.onNodeWithText(text(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()
        openSetAsDefault()
        composeRule.onNodeWithText(box).performClick()
        composeRule.onNodeWithText(text(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(false, true), saved)
    }

    private fun setSeasonSheetAt(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        var actual = 0f
        setSeasonSheet(anime = { seasonAnime() }, onFontScale = { actual = it })
        assertEquals(fontScale, actual, 0.001f)
    }

    @Test
    @Config(qualifiers = "w411dp-h500dp")
    fun `newUiSeasonFooterIsFixedAt14`() {
        setSeasonSheetAt(1.4f)
        assertFixedFooter(seasonCount(AYMR.plurals.entry_sheet_of_seasons, 0), lastRow = fillerRow)
    }

    @Test
    @Config(qualifiers = "w411dp-h500dp")
    fun `newUiSeasonFooterScrollsAt15`() {
        setSeasonSheetAt(1.5f)
        assertScrollingFooter(seasonCount(AYMR.plurals.entry_sheet_of_seasons, 0))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonFilterTabBadgeCountsTheActivePairs`() {
        var current by mutableStateOf(seasonAnime())
        setSeasonSheet(anime = { current })
        val tab = composeRule.onNode(hasText(text(MR.strings.action_filter)) and hasClickAction())
        tab.assert(hasTextExactly(text(MR.strings.action_filter)))

        current = seasonAnime(Anime.SEASON_SHOW_UNSEEN or Anime.SEASON_SHOW_STARTED)
        composeRule.waitForIdle()

        tab.assert(hasTextExactly(text(MR.strings.action_filter), "2"))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonFilterTabBadgeCountsTheLockedPair`() {
        setDownloadedOnly(true)
        setSeasonSheet(anime = { seasonAnime() })

        composeRule.onNode(hasText(text(MR.strings.action_filter)) and hasClickAction())
            .assert(hasTextExactly(text(MR.strings.action_filter), "1"))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiSeasonFooterCutsALongTitle`() {
        val long = "A season title that is very long ".repeat(4).take(120)
        setSeasonSheet(anime = { seasonAnime().copy(title = long) })

        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_only_for, long), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }

        assertTrue("the title is cut with an ellipsis", layouts.single().isLineEllipsized(0))
        composeRule.onNodeWithText(setAsDefaultWord).assertIsDisplayed()
        composeRule.onNodeWithText(resetToDefaultsWord).assertDoesNotExist()
    }

    private fun assertSwitchRowsPlace(fontScale: Float, below: Boolean) {
        RuntimeEnvironment.setFontScale(fontScale)
        setSeasonSheet(anime = { seasonAnime(Anime.SEASON_OVERLAY_DOWNLOADED_MASK) })
        openTab(MR.strings.action_display)
        val page = text(AYMR.strings.entry_sheet_name_seasons_by)
        val card = composeRule.onNode(hasContentDescription(downloadedRow) and inPageWith(page))
            .getUnclippedBoundsInRoot()
        val first = switchRow(downloadedRow).getUnclippedBoundsInRoot()

        if (below) {
            assertTrue("the row is below the card: $card, $first", first.top >= card.bottom)
        } else {
            assertTrue("the row is beside the card: $card, $first", first.left >= card.right)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiSeasonSwitchRowsAreBesideTheCard`() = assertSwitchRowsPlace(1f, below = false)

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiSeasonSwitchRowsAreBelowTheCardAt13`() = assertSwitchRowsPlace(1.3f, below = true)

    @Test
    @Config(qualifiers = "w320dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiSeasonSwitchRowsAreBelowTheCardAtScale2`() = assertSwitchRowsPlace(2f, below = true)

    private fun assertSeasonTextIsNotCut(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        val first = season(1, number = 2.0, title = "Last Train II")
        setSeasonSheet(anime = { seasonAnime(seasonBadgeFlags.reduce(Long::or)) }, seasons = listOf(first))
        // The first title, its name example and the footer title end in an ellipsis by design.
        val footerTitle = text(AYMR.strings.entry_sheet_only_for, anime.title)
        val ellipsisByDesign = setOf("Last Train II", footerTitle)

        listOf(
            MR.strings.action_filter to bookmarkedRow,
            MR.strings.action_sort to text(AYMR.strings.entry_sheet_sort_by),
            MR.strings.action_display to text(AYMR.strings.entry_sheet_name_seasons_by),
        ).forEach { (tab, marker) ->
            openTab(tab)
            assertNoTextIsCut(marker, ellipsisByDesign)
            noLineEndsInsideAWord(marker)
        }
        // The page check does not reach the tab row, or the footer while it is fixed.
        val outside = listOf(MR.strings.action_filter, MR.strings.action_sort, MR.strings.action_display)
            .map { text(it) } + if (fontScale < 1.5f) listOf(setAsDefaultWord) else emptyList()
        for (value in outside) {
            val layouts = mutableListOf<TextLayoutResult>()
            composeRule.onNode(hasText(value) and hasNoClickAction(), useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            assertTrue("'$value' is ellipsized", !layout.isLineEllipsized(layout.lineCount - 1))
            assertEquals("'$value' is on one line", 1, layout.lineCount)
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiSeasonTextIsNotCutAt320dp`() = assertSeasonTextIsNotCut(1f)

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiSeasonTextIsNotCutAt411dp`() = assertSeasonTextIsNotCut(1f)

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiSeasonTextIsNotCutAtScale13`() = assertSeasonTextIsNotCut(1.3f)

    @Test
    @Config(qualifiers = "w320dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiSeasonTextIsNotCutAt320dpAndScale2`() = assertSeasonTextIsNotCut(2f)

    @Test
    @Config(qualifiers = "w320dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `germanDownloadedPairKeepsWholeWords`() {
        var width by mutableStateOf(320)
        composeRule.setContent {
            SeasonSheetPreview(germanDownloadedPair = true, sheetWidthDp = width)
        }

        for (sheetWidth in listOf(320, 360)) {
            width = sheetWidth
            composeRule.waitForIdle()
            noLineEndsInsideAWord("Heruntergeladen")
            val first = word("Heruntergeladen", "Heruntergeladen").getUnclippedBoundsInRoot()
            val second = word("Heruntergeladen", "Nicht heruntergeladen").getUnclippedBoundsInRoot()
            // The longest word fits half of a 360 dp sheet, but not half of a 320 dp sheet.
            if (sheetWidth == 320) {
                assertTrue("stacked: $first, $second", second.top >= first.bottom)
                assertEquals("left edge", first.left, second.left)
            } else {
                assertEquals("side by side", first.top, second.top)
            }
            val unseen = word(unseenRow, unseenRow).getUnclippedBoundsInRoot()
            val seen = word(unseenRow, seenHalf).getUnclippedBoundsInRoot()
            assertEquals("a pair that fits stays on one line at $sheetWidth", unseen.top, seen.top)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonGroupsHaveNames`() {
        setSeasonSheet(anime = { seasonAnime() })
        seasonPairNames().forEach { (first, _) ->
            composeRule.onNode(hasContentDescription(first) and inPageWith(bookmarkedRow)).assertExists()
        }
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        composeRule.onNode(hasContentDescription(sortBy) and isSelectableGroup()).assertExists()
        val reverse = text(AYMR.strings.entry_sheet_reverse_order)
        word(sortBy, text(AYMR.strings.entry_sheet_sort_source)).assert(
            SemanticsMatcher("click label is '$reverse'") {
                it.config.getOrNull(SemanticsActions.OnClick)?.label == reverse
            },
        )
        openTab(MR.strings.action_display)
        listOf(MR.strings.action_display_mode, AYMR.strings.entry_sheet_name_seasons_by).forEach {
            composeRule.onNode(hasContentDescription(text(it)) and isSelectableGroup()).assertExists()
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiSeasonTabRowStaysInPlace`() {
        setSeasonSheet()
        val tabTitle = text(MR.strings.action_filter)
        val filterTabTop = top(tabTitle)

        for (tab in listOf(MR.strings.action_sort, MR.strings.action_display)) {
            openTab(tab)
            assertEquals(filterTabTop, top(tabTitle))
            composeRule.onNodeWithText(setAsDefaultWord).assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiSeasonRowsHaveTheirMinimumHeight`() {
        setSeasonSheet(anime = { seasonAnime() })
        openTab(MR.strings.action_sort)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        seasonSortNames().forEach {
            val bounds = word(sortBy, it).getUnclippedBoundsInRoot()
            assertTrue("sort row $it", bounds.bottom - bounds.top >= 54.dp - 0.5.dp)
        }
        openTab(MR.strings.action_display)
        seasonBadgeNames().forEach {
            val bounds = switchRow(it).getUnclippedBoundsInRoot()
            assertTrue("switch row $it", bounds.bottom - bounds.top >= 48.dp - 0.5.dp)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonCoverComesFromTheTitle`() {
        val requests = CopyOnWriteArrayList<Any>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context)
                .components {
                    add(
                        Interceptor { chain ->
                            requests += chain.request.data
                            ErrorResult(null, chain.request, IOException("recorded"))
                        },
                    )
                }
                .build(),
        )
        val titled = seasonAnime().copy(thumbnailUrl = "https://example.org/cover.jpg")
        setSeasonSheet(anime = { titled })
        openTab(MR.strings.action_display)
        composeRule.waitUntil { requests.isNotEmpty() }

        assertEquals(setOf<Any>(titled.asAnimeCover()), requests.toSet())
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiSeasonCoverIsRequestedWithoutAUrl`() {
        val requests = CopyOnWriteArrayList<Any>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context)
                .components {
                    add(
                        Interceptor { chain ->
                            requests += chain.request.data
                            ErrorResult(null, chain.request, IOException("recorded"))
                        },
                    )
                }
                .build(),
        )
        // A custom cover loads for a title that has no thumbnail URL.
        val titled = seasonAnime().copy(thumbnailUrl = null)
        setSeasonSheet(anime = { titled })
        openTab(MR.strings.action_display)
        composeRule.waitUntil { requests.isNotEmpty() }

        assertEquals(setOf<Any>(titled.asAnimeCover()), requests.toSet())
    }

    @Test
    @Config(qualifiers = "w320dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiSeasonCardBadgesDoNotOverlapAtScale2`() {
        RuntimeEnvironment.setFontScale(2f)
        setSeasonSheet(anime = { seasonAnime(seasonBadgeFlags.reduce(Long::or)) })
        openTab(MR.strings.action_display)
        val page = text(AYMR.strings.entry_sheet_name_seasons_by)
        val marks = seasonBadgeNames().map { name ->
            name to composeRule.onNode(hasContentDescription(name) and inPageWith(page), useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
        }

        for ((index, mark) in marks.withIndex()) {
            val (name, a) = mark
            for ((otherName, b) in marks.drop(index + 1)) {
                val apart = a.right <= b.left || b.right <= a.left || a.bottom <= b.top || b.bottom <= a.top
                assertTrue("$name covers $otherName: $a and $b", apart)
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun layoutTileShowsTheFocusOutlineOnItsPicture() {
        lateinit var inputModeManager: InputModeManager
        var primaryArgb = 0
        var density = 1f
        composeRule.setContent {
            TachiyomiPreviewTheme {
                inputModeManager = LocalInputModeManager.current
                primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
                density = LocalDensity.current.density
                LayoutTiles(
                    label = "Display mode",
                    tiles = listOf(
                        LayoutTile(0, "Compact", LayoutPicture.COMPACT),
                        LayoutTile(1, "List", LayoutPicture.LIST),
                    ),
                    selected = 0,
                    covers = emptyList(),
                    onSelect = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }

        for (name in listOf("List", "Compact")) {
            val node = composeRule.onNode(hasText(name) and hasClickAction())
            node.requestFocus()
            composeRule.waitForIdle()
            node.assertIsFocused()
            val pixels = node.captureToImage().toPixelMap()
            // The picture box starts 4 dp down. Only a 2 dp outline reaches 1.5 dp into it.
            val y = (5.5f * density).toInt()
            assertEquals("$name outline", primaryArgb, pixels[pixels.width / 2, y].toArgb())
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun layoutTileAndEmptyCoverUseTheThemeColors() {
        lateinit var colors: ColorScheme
        var density = 1f
        composeRule.setContent {
            TachiyomiPreviewTheme {
                colors = MaterialTheme.colorScheme
                density = LocalDensity.current.density
                Column(Modifier.background(colors.surfaceContainer)) {
                    LayoutTiles(
                        label = "Display mode",
                        tiles = listOf(
                            LayoutTile(0, "Compact", LayoutPicture.COMPACT),
                            LayoutTile(1, "List", LayoutPicture.LIST),
                        ),
                        selected = 0,
                        covers = emptyList(),
                        onSelect = {},
                    )
                    PlainCover(null, Modifier.size(40.dp).testTag("empty cover"))
                }
            }
        }
        composeRule.waitForIdle()

        // 30 dp left of the middle is inside the picture box and clear of the picture.
        fun colorsOf(name: String): Pair<Int, Int> {
            val pixels = composeRule.onNode(hasText(name) and hasClickAction()).captureToImage().toPixelMap()
            val middle = pixels.width / 2
            val fill = pixels[middle - (30 * density).toInt(), (33 * density).toInt()]
            val outline = pixels[middle, (4 * density).toInt()]
            return fill.toArgb() to outline.toArgb()
        }
        assertEquals(colors.secondaryContainer.toArgb() to colors.primary.toArgb(), colorsOf("Compact"))
        assertEquals(colors.surfaceContainer.toArgb() to colors.surfaceContainer.toArgb(), colorsOf("List"))
        val cover = composeRule.onNodeWithTag("empty cover").captureToImage().toPixelMap()
        assertEquals(colors.surfaceContainerHighest.toArgb(), cover[cover.width / 2, cover.height / 2].toArgb())
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun compactTileTitleLineIsClearOnEveryCover() {
        val coverColors = mapOf("white" to Color.White, "black" to Color.Black)
        val requests = answerCovers {
            SuccessResult(
                image = ColorImage(coverColors.getValue(it.data as String).toArgb()),
                request = it,
                dataSource = DataSource.MEMORY,
            )
        }
        val covers = listOf(null, "white", "black")
        val apps = listOf(false, true).associateWith {
            TachiyomiColorScheme.getColorScheme(isDark = it, isAmoled = false)
        }
        var density = 1f
        composeRule.setContent {
            density = LocalDensity.current.density
            Column {
                for ((isDark, app) in apps) {
                    for (cover in covers) {
                        MaterialTheme(colorScheme = app) {
                            LayoutTiles(
                                label = "Display mode",
                                tiles = listOf(LayoutTile(0, "dark=$isDark $cover", LayoutPicture.COMPACT)),
                                selected = 0,
                                covers = listOf(cover),
                                onSelect = {},
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) { requests.size >= 8 }
        composeRule.waitForIdle()

        val failures = mutableListOf<String>()
        for ((isDark, app) in apps) {
            for (cover in covers) {
                val name = "dark=$isDark $cover"
                val pixels = composeRule.onNode(hasText(name) and hasClickAction()).captureToImage().toPixelMap()

                // Offsets from the middle of the tile. The left cover is 24 to 2 dp left of it.
                fun at(left: Int, top: Int) =
                    pixels[pixels.width / 2 - (left * density).toInt(), (top * density).toInt()]
                val coverColor = coverColors[cover] ?: app.surfaceContainerHighest
                assertEquals("$name cover", coverColor.toArgb(), at(left = 13, top = 25).toArgb())
                val line = at(left = 13, top = 45)
                val beside = at(left = 22, top = 45)
                if (line.toArgb() != Color.White.toArgb()) failures += "$name line is $line"
                val ratio = contrastRatio(beside, line)
                if (ratio < 3.0) failures += "$name line contrast is $ratio"
            }
        }
        assertEquals("", failures.joinToString("\n"))
    }

    @Test
    fun `badgeColorsAreClearOnTheEmptyCover`() {
        for (isDark in listOf(false, true)) {
            val scheme = TachiyomiColorScheme.getColorScheme(isDark = isDark, isAmoled = false)
            for ((name, color) in listOf("secondary" to scheme.secondary, "tertiary" to scheme.tertiary)) {
                val ratio = contrastRatio(scheme.surfaceContainerHighest, color)
                assertTrue("dark=$isDark $name is $ratio", ratio >= 3.0)
            }
        }
    }

    // The pixel in the middle of the top edge, where a 2 dp outline draws.
    private fun topEdgeColor(node: SemanticsNodeInteraction): Int {
        val pixels = node.captureToImage().toPixelMap()
        return pixels[pixels.width / 2, 0].toArgb()
    }
}
