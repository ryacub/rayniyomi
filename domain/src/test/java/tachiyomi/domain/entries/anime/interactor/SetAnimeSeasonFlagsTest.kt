package tachiyomi.domain.entries.anime.interactor

import aniyomi.domain.anime.SeasonDisplayMode
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.entries.anime.repository.AnimeRepository

class SetAnimeSeasonFlagsTest {

    private val shown = Anime.create().copy(
        id = 7L,
        seasonFlags = Anime.SEASON_SORT_SEASON or
            Anime.SEASON_SORT_DESC or
            Anime.SEASON_OVERLAY_UNSEEN_MASK or
            Anime.SEASON_OVERLAY_LOCAL_MASK or
            Anime.SEASON_OVERLAY_CONT_MASK,
    )

    private val filterMask = Anime.SEASON_DOWNLOADED_MASK or
        Anime.SEASON_UNSEEN_MASK or
        Anime.SEASON_STARTED_MASK or
        Anime.SEASON_COMPLETED_MASK or
        Anime.SEASON_BOOKMARKED_MASK or
        Anime.SEASON_FILLERMARKED_MASK

    private val allBits = Anime.create().copy(id = 7L, seasonFlags = -1L)

    private var stored = shown
    private val repository = mockk<AnimeRepository>(relaxed = true) {
        coEvery { getAnimeById(shown.id) } answers { stored }
        coEvery { updateAnime(match { it.id == shown.id }) } answers {
            stored = stored.copy(seasonFlags = firstArg<AnimeUpdate>().seasonFlags ?: stored.seasonFlags)
            true
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Setting::class)
    fun `a change keeps the settings that were saved after the title was read`(setting: Setting) = runTest {
        val before = shown.seasonFlags xor setting.mask.inv()
        stored = shown.copy(seasonFlags = before)

        val result = setting.write(SetAnimeSeasonFlags(repository), shown)

        result shouldBe true
        stored.seasonFlags shouldBe ((before and setting.mask.inv()) or setting.bits)
        coVerify(exactly = 1) { repository.updateAnime(any()) }
    }

    @ParameterizedTest(name = "shown direction {0}")
    @ValueSource(longs = [Anime.SEASON_SORT_ASC, Anime.SEASON_SORT_DESC])
    fun `a tap on the current sort changes only the direction`(direction: Long) = runTest {
        val tapped = shown.copy(
            seasonFlags = (shown.seasonFlags and Anime.SEASON_SORT_DIR_MASK.inv()) or direction,
        )
        val before = tapped.seasonFlags xor (Anime.SEASON_SORT_MASK or Anime.SEASON_SORT_DIR_MASK).inv()
        stored = tapped.copy(seasonFlags = before)

        SetAnimeSeasonFlags(repository).awaitSetSortingModeOrFlipOrder(tapped, Anime.SEASON_SORT_SEASON)

        stored.seasonFlags shouldBe (before xor Anime.SEASON_SORT_DIR_MASK)
    }

    @Test
    fun `a sort tap uses the sort and direction of the shown title`() = runTest {
        val sortBits = Anime.SEASON_SORT_MASK or Anime.SEASON_SORT_DIR_MASK
        val before = (shown.seasonFlags and sortBits.inv()) or Anime.SEASON_SORT_ALPHABET or Anime.SEASON_SORT_ASC
        stored = shown.copy(seasonFlags = before)

        SetAnimeSeasonFlags(repository).awaitSetSortingModeOrFlipOrder(shown, Anime.SEASON_SORT_SEASON)

        stored.seasonFlags shouldBe before
    }

    @Test
    fun `reset clears all six filters in one write and keeps every other bit`() = runTest {
        val updates = mutableListOf<AnimeUpdate>()
        val repository = capturingRepository(updates)

        val result = SetAnimeSeasonFlags(repository).awaitResetFilters(allBits, keepDownloaded = false)

        result shouldBe true
        updates.size shouldBe 1
        updates.single().id shouldBe allBits.id
        updates.single().seasonFlags shouldBe (-1L and filterMask.inv())
    }

    @Test
    fun `reset keeps the stored downloaded bits when asked`() = runTest {
        val updates = mutableListOf<AnimeUpdate>()
        val repository = capturingRepository(updates)

        SetAnimeSeasonFlags(repository).awaitResetFilters(allBits, keepDownloaded = true)

        updates.single().seasonFlags shouldBe
            (-1L and (filterMask and Anime.SEASON_DOWNLOADED_MASK.inv()).inv())
    }

    @Test
    fun `reset reads the stored flags, not the passed title`() = runTest {
        val updates = mutableListOf<AnimeUpdate>()
        val stored = allBits.copy(seasonFlags = Anime.SEASON_SORT_SOURCE or Anime.SEASON_SHOW_UNSEEN)
        val repository = capturingRepository(updates, stored)

        SetAnimeSeasonFlags(repository).awaitResetFilters(allBits, keepDownloaded = false)

        updates.single().seasonFlags shouldBe Anime.SEASON_SORT_SOURCE
    }

    @Test
    fun `sort reset writes mode and direction in one write and keeps every other bit`() = runTest {
        val sortMask = Anime.SEASON_SORT_MASK or Anime.SEASON_SORT_DIR_MASK
        val cases = listOf(
            Anime.SEASON_SORT_SOURCE to Anime.SEASON_SORT_DESC,
            Anime.SEASON_SORT_SEASON to Anime.SEASON_SORT_ASC,
        )

        cases.forEach { (mode, direction) ->
            val updates = mutableListOf<AnimeUpdate>()
            val repository = capturingRepository(updates)

            val result = SetAnimeSeasonFlags(repository).awaitSetSortingModeAndOrder(allBits, mode, direction)

            result shouldBe true
            updates.size shouldBe 1
            updates.single().seasonFlags shouldBe ((-1L and sortMask.inv()) or mode or direction)
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = Setting::class, names = ["\\w+_OVERLAY"], mode = EnumSource.Mode.MATCH_ALL)
    fun `a badge switch changes only its own flag, on and off`(setting: Setting) = runTest {
        val writers: Map<Setting, suspend SetAnimeSeasonFlags.(Anime, Boolean) -> Boolean> = mapOf(
            Setting.DOWNLOADED_OVERLAY to { title, on -> awaitSetDownloadedOverlay(title, on) },
            Setting.UNSEEN_OVERLAY to { title, on -> awaitSetUnseenOverlay(title, on) },
            Setting.LOCAL_OVERLAY to { title, on -> awaitSetLocalOverlay(title, on) },
            Setting.LANG_OVERLAY to { title, on -> awaitSetLangOverlay(title, on) },
            Setting.CONTINUE_OVERLAY to { title, on -> awaitSetContinueOverlay(title, on) },
        )
        val write = writers.getValue(setting)

        for (before in listOf(0L, -1L)) {
            for (on in listOf(true, false)) {
                stored = shown.copy(seasonFlags = before)

                SetAnimeSeasonFlags(repository).write(shown, on)

                val expected = (before and setting.mask.inv()) or if (on) setting.mask else 0L
                stored.seasonFlags shouldBe expected
            }
        }
    }

    @Test
    fun `sort reset keeps the settings that were saved after the title was read`() = runTest {
        val sortBits = Anime.SEASON_SORT_MASK or Anime.SEASON_SORT_DIR_MASK
        stored = shown.copy(seasonFlags = -1L)

        SetAnimeSeasonFlags(repository)
            .awaitSetSortingModeAndOrder(shown, Anime.SEASON_SORT_SOURCE, Anime.SEASON_SORT_DESC)

        stored.seasonFlags shouldBe
            ((-1L and sortBits.inv()) or Anime.SEASON_SORT_SOURCE or Anime.SEASON_SORT_DESC)
    }

    private fun capturingRepository(updates: MutableList<AnimeUpdate>, item: Anime = allBits) =
        mockk<AnimeRepository>(relaxed = true) {
            coEvery { getAnimeById(any()) } returns item
            coEvery { updateAnime(capture(updates)) } returns true
        }

    enum class Setting(
        val mask: Long,
        val bits: Long,
        val write: suspend SetAnimeSeasonFlags.(Anime) -> Boolean,
    ) {
        DOWNLOADED_FILTER(
            Anime.SEASON_DOWNLOADED_MASK,
            Anime.SEASON_SHOW_DOWNLOADED,
            { awaitSetDownloadedFilter(it, Anime.SEASON_SHOW_DOWNLOADED) },
        ),
        UNSEEN_FILTER(
            Anime.SEASON_UNSEEN_MASK,
            Anime.SEASON_SHOW_SEEN,
            { awaitSetUnseenFilter(it, Anime.SEASON_SHOW_SEEN) },
        ),
        STARTED_FILTER(
            Anime.SEASON_STARTED_MASK,
            Anime.SEASON_SHOW_STARTED,
            { awaitSetStartedFilter(it, Anime.SEASON_SHOW_STARTED) },
        ),
        COMPLETED_FILTER(
            Anime.SEASON_COMPLETED_MASK,
            Anime.SEASON_SHOW_NOT_COMPLETED,
            { awaitSetCompletedFilter(it, Anime.SEASON_SHOW_NOT_COMPLETED) },
        ),
        BOOKMARKED_FILTER(
            Anime.SEASON_BOOKMARKED_MASK,
            Anime.SEASON_SHOW_BOOKMARKED,
            { awaitSetBookmarkedFilter(it, Anime.SEASON_SHOW_BOOKMARKED) },
        ),
        FILLERMARKED_FILTER(
            Anime.SEASON_FILLERMARKED_MASK,
            Anime.SEASON_SHOW_NOT_FILLERMARKED,
            { awaitSetFillermarkedFilter(it, Anime.SEASON_SHOW_NOT_FILLERMARKED) },
        ),
        NEW_SORT(
            Anime.SEASON_SORT_MASK or Anime.SEASON_SORT_DIR_MASK,
            Anime.SEASON_SORT_ALPHABET or Anime.SEASON_SORT_ASC,
            { awaitSetSortingModeOrFlipOrder(it, Anime.SEASON_SORT_ALPHABET) },
        ),
        GRID_MODE(
            Anime.SEASON_GRID_DISPLAY_MODE_MASK,
            2L shl Anime.SEASON_GRID_DISPLAY_MODE_BIT_OFFSET,
            { awaitSetGridMode(it, SeasonDisplayMode.CoverOnlyGrid) },
        ),
        GRID_SIZE(
            Anime.SEASON_GRID_DISPLAY_SIZE_MASK,
            5L shl Anime.SEASON_GRID_DISPLAY_SIZE_BIT_OFFSET,
            { awaitSetGridSize(it, 5) },
        ),
        DOWNLOADED_OVERLAY(
            Anime.SEASON_OVERLAY_DOWNLOADED_MASK,
            Anime.SEASON_OVERLAY_DOWNLOADED_MASK,
            { awaitSetDownloadedOverlay(it, true) },
        ),
        UNSEEN_OVERLAY(
            Anime.SEASON_OVERLAY_UNSEEN_MASK,
            0L,
            { awaitSetUnseenOverlay(it, false) },
        ),
        LOCAL_OVERLAY(
            Anime.SEASON_OVERLAY_LOCAL_MASK,
            0L,
            { awaitSetLocalOverlay(it, false) },
        ),
        LANG_OVERLAY(
            Anime.SEASON_OVERLAY_LANG_MASK,
            Anime.SEASON_OVERLAY_LANG_MASK,
            { awaitSetLangOverlay(it, true) },
        ),
        CONTINUE_OVERLAY(
            Anime.SEASON_OVERLAY_CONT_MASK,
            0L,
            { awaitSetContinueOverlay(it, false) },
        ),
        DISPLAY_MODE(
            Anime.SEASON_DISPLAY_MODE_MASK,
            Anime.SEASON_DISPLAY_MODE_NUMBER,
            { awaitSetDisplayMode(it, Anime.SEASON_DISPLAY_MODE_NUMBER) },
        ),
    }
}
