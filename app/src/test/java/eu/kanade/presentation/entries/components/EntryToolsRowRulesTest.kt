package eu.kanade.presentation.entries.components

import eu.kanade.presentation.entries.components.EntrySortKind
import eu.kanade.presentation.entries.components.SeasonSortKind
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.aniyomi.AYMR

class EntryToolsRowRulesTest {

    @Test
    fun `entry sort kinds map to short names`() {
        entrySortShortName(EntrySortKind.NUMBER) shouldBe AYMR.strings.entry_tools_sort_number
        entrySortShortName(EntrySortKind.DATE) shouldBe AYMR.strings.entry_sheet_sort_upload_date
        entrySortShortName(EntrySortKind.SOURCE) shouldBe AYMR.strings.entry_sheet_sort_source
        entrySortShortName(EntrySortKind.NAME) shouldBe AYMR.strings.entry_sheet_sort_name
    }

    @Test
    fun `season sort kinds map to short names`() {
        seasonSortShortName(SeasonSortKind.NUMBER) shouldBe AYMR.strings.entry_tools_sort_number
        seasonSortShortName(SeasonSortKind.UPLOAD) shouldBe AYMR.strings.entry_sheet_sort_upload_date
        seasonSortShortName(SeasonSortKind.SOURCE) shouldBe AYMR.strings.entry_sheet_sort_source
        seasonSortShortName(SeasonSortKind.NAME) shouldBe AYMR.strings.entry_sheet_sort_name
        seasonSortShortName(SeasonSortKind.UNSEEN) shouldBe AYMR.strings.action_display_unseen_badge
        seasonSortShortName(SeasonSortKind.LAST_SEEN) shouldBe AYMR.strings.action_sort_last_seen
        seasonSortShortName(SeasonSortKind.FETCHED) shouldBe AYMR.strings.action_sort_episode_fetch_date
    }

    @Test
    fun `row below the title bar does not move`() {
        toolsRowShift(naturalTop = 300, toolbarBottom = 200) shouldBe 0
    }

    @Test
    fun `row at the title bar does not move`() {
        toolsRowShift(naturalTop = 200, toolbarBottom = 200) shouldBe 0
    }

    @Test
    fun `row behind the title bar moves to its lower edge`() {
        toolsRowShift(naturalTop = 50, toolbarBottom = 200) shouldBe 150
        toolsRowShift(naturalTop = 0, toolbarBottom = 200) shouldBe 200
    }

    @Test
    fun `filter count cases`() {
        activeFilterCount(emptyList()) shouldBe 0
        activeFilterCount(listOf(TriState.ENABLED_IS, TriState.ENABLED_NOT)) shouldBe 2
        activeFilterCount(listOf(TriState.ENABLED_IS), rangeActive = true) shouldBe 2
        activeFilterCount(emptyList(), scanlatorActive = true) shouldBe 1
    }

    @Test
    fun `next filter state follows the three taps`() {
        nextFilterState(TriState.DISABLED) shouldBe TriState.ENABLED_IS
        nextFilterState(TriState.ENABLED_IS) shouldBe TriState.ENABLED_NOT
        nextFilterState(TriState.ENABLED_NOT) shouldBe TriState.DISABLED
    }
}
