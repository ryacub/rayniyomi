package eu.kanade.presentation

import android.app.Application
import android.graphics.Rect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.library.components.CardProgress
import eu.kanade.presentation.library.components.LibraryCard
import eu.kanade.presentation.library.components.LibraryCardModel
import eu.kanade.presentation.library.components.LibraryCategoryChip
import eu.kanade.presentation.library.components.LibraryCategoryChips
import eu.kanade.presentation.library.components.LibraryPillText
import eu.kanade.presentation.library.components.LibrarySortRow
import eu.kanade.presentation.library.components.PillMedia
import eu.kanade.presentation.library.components.PillStatus
import eu.kanade.presentation.updates.anime.AnimeUpdatesUiModel
import eu.kanade.presentation.updates.anime.animeUpdatesCardItems
import eu.kanade.presentation.updates.manga.MangaUpdatesUiModel
import eu.kanade.presentation.updates.manga.mangaUpdatesCardItems
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesItem
import eu.kanade.tachiyomi.ui.updates.manga.MangaUpdatesItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.updates.anime.model.AnimeUpdatesWithRelations
import tachiyomi.domain.updates.manga.model.MangaUpdatesWithRelations
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import java.time.LocalDate

private const val ROW_TITLE = "Row title"
private const val CARD_TITLE = "Frieren: Beyond Journey's End"
private val today = LocalDate.of(2026, 12, 10)

private enum class Indicator(
    val anime: AnimeDownload.State,
    val manga: MangaDownload.State,
    val progress: Int = 0,
) {
    NOT_DOWNLOADED(AnimeDownload.State.NOT_DOWNLOADED, MangaDownload.State.NOT_DOWNLOADED),
    QUEUE(AnimeDownload.State.QUEUE, MangaDownload.State.QUEUE),
    QUARTER(AnimeDownload.State.DOWNLOADING, MangaDownload.State.DOWNLOADING, 25),
    THREE_QUARTERS(AnimeDownload.State.DOWNLOADING, MangaDownload.State.DOWNLOADING, 75),
    DOWNLOADED(AnimeDownload.State.DOWNLOADED, MangaDownload.State.DOWNLOADED),
    ERROR(AnimeDownload.State.ERROR, MangaDownload.State.ERROR),
}

private enum class Media { ANIME, MANGA }

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w390dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SelectedItemColorsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val scene by lazy { ThemeScene(composeRule) }
    private val colors: ColorScheme get() = scene.colors

    @Test
    fun `selected parts use the paired color in the default theme`() = assertSelectedParts(DefaultThemeCases)

    @Test
    fun `selected parts use the paired color in the Doom and Matrix palettes`() =
        assertSelectedParts(PaletteThemeCases)

    @Test
    fun `download indicator on a row that is not selected keeps its colors`() {
        scene.start()
        val case = ThemeCase(AppTheme.DEFAULT, isDark = false)
        Media.entries.forEach { media ->
            scene.show(case, row(media, selected = false, indicator = Indicator.QUARTER))
            var area = indicatorArea()
            var bitmap = scene.bitmap()
            assertTrue("$media 25%", bitmap.countOf(colors.onSurfaceVariant, area) >= 40)
            bitmap.assertPixel(colors.onSurfaceVariant, area.centerX(), area.centerY(), "$media 25% center")

            scene.show(case, row(media, selected = false, indicator = Indicator.THREE_QUARTERS))
            area = indicatorArea()
            bitmap = scene.bitmap()
            assertTrue("$media 75%", bitmap.countOf(colors.onSurfaceVariant, area) >= 40)
            bitmap.assertPixel(colors.background, area.centerX(), area.centerY(), "$media 75% center")
        }
    }

    @Test
    fun `older themes keep their colors when the pair is not readable`() {
        scene.start()
        val dusk = ThemeCase(AppTheme.MIDNIGHT_DUSK, isDark = true)

        scene.show(dusk, card(isSelected = true))
        assertEquals(colors.onSurface, textColorOf(CARD_TITLE))
        assertBar(colors.primary, colors.outlineVariant)

        scene.show(dusk, row(Media.ANIME, selected = true, seen = true))
        val readColors = composeRule.textColorsIn(rowBounds())
        assertEquals(List(2) { colors.onSurface.copy(alpha = DISABLED_ALPHA) }, readColors)

        scene.show(ThemeCase(AppTheme.CLOUDFLARE, isDark = false), categoryChips())
        assertChipDot(colors.primary)
    }

    @Test
    fun `card that is not selected keeps its colors`() {
        scene.start()
        scene.show(ThemeCase(AppTheme.DEFAULT, isDark = false), card(isSelected = false))

        assertEquals(colors.onSurface, textColorOf(CARD_TITLE))
        val card = composeRule.onNodeWithTag("card").pixelBounds()
        scene.bitmap().assertPixel(colors.outlineVariant, card.left + card.width() * 3 / 4, barY(card), "track")
    }

    private fun assertSelectedParts(cases: List<ThemeCase>) {
        scene.start()
        cases.forEach { case ->
            assertSelectedCard(case)
            Media.entries.forEach { media ->
                assertSelectedRows(case, media)
                assertSelectedDownloadIndicators(case, media)
            }
            assertSelectedSortRow(case)

            scene.show(case, categoryChips())
            assertChipDot(colors.onPrimaryContainer)
        }
    }

    private fun assertSelectedCard(case: ThemeCase) {
        scene.show(case, card(isSelected = true))
        val paired = colors.onSecondaryContainer
        val track = paired.copy(alpha = 0.3f).compositeOver(colors.secondaryContainer)
        val card = composeRule.onNodeWithTag("card").pixelBounds()

        val textColors = composeRule.textColorsIn(Rect(card.left, barY(card), card.right, card.bottom))
        assertEquals("$case card text", List(4) { paired }, textColors)
        assertBar(paired, track)

        val smallLine = composeRule
            .onNodeWithText("Madhouse", substring = true, useUnmergedTree = true)
            .pixelBounds()
        val source = composeRule.onNodeWithText("AnimeKai", useUnmergedTree = true).pixelBounds()
        val divider = Rect(card.left, smallLine.bottom, card.right, source.top)
        assertTrue("$case divider", scene.bitmap().countOf(track, divider) >= 300)
    }

    private fun assertSelectedRows(case: ThemeCase, media: Media) {
        scene.show(case, row(media, selected = true, marked = true))
        val paired = colors.onSecondaryContainer
        assertEquals("$case $media unread text", List(4) { paired }, composeRule.textColorsIn(rowBounds()))
        val labels = buildList {
            add(context.stringResource(MR.strings.unread))
            add(context.stringResource(MR.strings.action_filter_bookmarked))
            if (media == Media.ANIME) add(context.stringResource(AYMR.strings.action_filter_fillermarked))
        }
        val bitmap = scene.bitmap()
        labels.forEach { label ->
            val icon = composeRule.onNodeWithContentDescription(label, useUnmergedTree = true).pixelBounds()
            assertTrue("$case $media icon $label", bitmap.countOf(paired, icon) >= 20)
        }

        scene.show(case, row(media, selected = true, seen = true))
        assertEquals(
            "$case $media read text",
            List(2) { colors.onSecondaryContainer },
            composeRule.textColorsIn(rowBounds()),
        )
    }

    private fun assertSelectedDownloadIndicators(case: ThemeCase, media: Media) {
        Indicator.entries.forEach { indicator ->
            scene.show(case, row(media, selected = true, indicator = indicator))
            val area = indicatorArea()
            val bitmap = scene.bitmap()
            assertTrue("$case $media $indicator", bitmap.countOf(colors.onSecondaryContainer, area) >= 40)
            if (indicator == Indicator.THREE_QUARTERS) {
                bitmap.assertPixel(colors.secondaryContainer, area.centerX(), area.centerY(), "$case $media center")
            }
            if (indicator == Indicator.ERROR) {
                composeRule
                    .onNodeWithContentDescription(
                        context.stringResource(AYMR.strings.download_error),
                        useUnmergedTree = true,
                    )
                    .assertExists()
            }
        }
    }

    private fun assertSelectedSortRow(case: ThemeCase) {
        scene.show(case) { LibrarySortRow(label = "Name", icon = Icons.Default.ArrowUpward, onClick = {}) }
        val row = composeRule.onNodeWithText("Name").pixelBounds()
        val iconArea = Rect(row.left, row.top, row.left + px(48), row.bottom)
        assertTrue("$case sort icon", scene.bitmap().countOf(colors.onSecondaryContainer, iconArea) >= 20)
    }

    private fun assertBar(filled: Color, track: Color) {
        val card = composeRule.onNodeWithTag("card").pixelBounds()
        val bitmap = scene.bitmap()
        bitmap.assertPixel(filled, card.left + card.width() / 4, barY(card), "progress")
        bitmap.assertPixel(track, card.left + card.width() * 3 / 4, barY(card), "track")
    }

    private fun assertChipDot(expected: Color) {
        val chip = composeRule.onNodeWithText("Favorites (12)").pixelBounds()
        scene.bitmap().assertPixel(expected, chip.left + px(16), chip.centerY(), "chip dot")
    }

    // The bar is below the 2:3 cover, and its center is 1.5 dp below the cover.
    private fun barY(card: Rect): Int = card.top + card.width() * 3 / 2 + px(3) / 2

    private fun px(dp: Int): Int = with(composeRule.density) { dp.dp.roundToPx() }

    private fun rowBounds(): Rect = composeRule.onNodeWithText(ROW_TITLE).pixelBounds()

    // The indicator is the last 40 dp of the row, before the 12 dp end padding.
    private fun indicatorArea(): Rect {
        val row = rowBounds()
        return Rect(row.right - px(52), row.top, row.right - px(12), row.bottom)
    }

    private fun textColorOf(text: String): Color =
        composeRule.textColorsIn(composeRule.onNodeWithText(text, useUnmergedTree = true).pixelBounds()).single()

    private fun card(isSelected: Boolean): @Composable () -> Unit = {
        Box(Modifier.width(180.dp)) {
            LibraryCard(
                model = cardModel,
                isSelected = isSelected,
                inSelectionMode = isSelected,
                onClick = {},
                onLongClick = {},
                onClickContinue = {},
                modifier = Modifier.testTag("card"),
            )
        }
    }

    private fun categoryChips(): @Composable () -> Unit = {
        LibraryCategoryChips(
            chips = listOf(LibraryCategoryChip("Default", 30), LibraryCategoryChip("Favorites", 12)),
            selectedIndex = 1,
            onClick = {},
        )
    }

    private fun row(
        media: Media,
        selected: Boolean,
        seen: Boolean = false,
        marked: Boolean = false,
        indicator: Indicator = Indicator.NOT_DOWNLOADED,
    ): @Composable () -> Unit = {
        LazyColumn {
            when (media) {
                Media.ANIME -> animeUpdatesCardItems(
                    lastUpdated = 0L,
                    uiModels = listOf(
                        AnimeUpdatesUiModel.Header(today),
                        AnimeUpdatesUiModel.Item(animeItem(selected, seen, marked, indicator)),
                    ),
                    selectionMode = selected,
                    onUpdateSelected = { _, _, _, _ -> },
                    onClickCover = {},
                    onClickUpdate = { _, _ -> },
                    onDownloadEpisode = { _, _ -> },
                )
                Media.MANGA -> mangaUpdatesCardItems(
                    lastUpdated = 0L,
                    uiModels = listOf(
                        MangaUpdatesUiModel.Header(today),
                        MangaUpdatesUiModel.Item(mangaItem(selected, seen, marked, indicator)),
                    ),
                    selectionMode = selected,
                    onUpdateSelected = { _, _, _, _ -> },
                    onClickCover = {},
                    onClickUpdate = {},
                    onDownloadChapter = { _, _ -> },
                )
            }
        }
    }

    private fun animeItem(selected: Boolean, seen: Boolean, marked: Boolean, indicator: Indicator) = AnimeUpdatesItem(
        update = AnimeUpdatesWithRelations(
            animeId = 1,
            animeTitle = ROW_TITLE,
            episodeId = 1,
            episodeName = "Episode 1",
            scanlator = null,
            seen = seen,
            bookmark = marked,
            fillermark = marked,
            lastSecondSeen = if (marked) 60_000 else 0,
            totalSeconds = if (marked) 1_200_000 else 0,
            sourceId = 1,
            dateFetch = 0,
            coverData = AnimeCover(animeId = 1, sourceId = 1, isAnimeFavorite = true, url = null, lastModified = 0),
        ),
        downloadStateProvider = { indicator.anime },
        downloadProgressProvider = { indicator.progress },
        selected = selected,
        fetchDate = today,
    )

    private fun mangaItem(selected: Boolean, seen: Boolean, marked: Boolean, indicator: Indicator) = MangaUpdatesItem(
        update = MangaUpdatesWithRelations(
            mangaId = 1,
            mangaTitle = ROW_TITLE,
            chapterId = 1,
            chapterName = "Chapter 1",
            scanlator = null,
            read = seen,
            bookmark = marked,
            lastPageRead = if (marked) 3 else 0,
            sourceId = 1,
            dateFetch = 0,
            coverData = MangaCover(mangaId = 1, sourceId = 1, isMangaFavorite = true, url = null, lastModified = 0),
        ),
        downloadStateProvider = { indicator.manga },
        downloadProgressProvider = { indicator.progress },
        selected = selected,
        fetchDate = today,
    )
}

private val cardModel = LibraryCardModel(
    coverData = AnimeCover(animeId = 1, sourceId = 1, isAnimeFavorite = true, url = null, lastModified = 0),
    title = CARD_TITLE,
    media = PillMedia.ANIME,
    pill = LibraryPillText(PillMedia.ANIME, PillStatus.Unviewed(4)),
    startedCount = 24,
    author = "Madhouse",
    source = "AnimeKai",
    progress = CardProgress.Episodes(seen = 24, total = 28),
    progressFraction = 0.5f,
    isDownloaded = true,
    isLocal = false,
    language = "",
    showContinue = true,
)
