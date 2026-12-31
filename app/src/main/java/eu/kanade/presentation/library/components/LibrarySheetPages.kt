package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.FilterHeader
import eu.kanade.presentation.components.SettingsSectionLabel
import eu.kanade.presentation.components.SheetCheckRow
import eu.kanade.presentation.components.SheetFilterRow
import eu.kanade.presentation.components.SheetRowGap
import eu.kanade.presentation.components.SheetRowText
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.components.SortChoiceList
import eu.kanade.presentation.entries.components.EntryFilterHeader
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.entryFilterSummary
import eu.kanade.presentation.entries.components.rememberCountFormat
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

internal const val LIBRARY_RESET_BELOW_SCALE = 1.3f

/** From the header of a library sheet to the first pill, row or tile outline. */
internal val LibraryHeaderGap = 12.dp

internal fun librarySheetTitle(page: Int): StringResource = when (page) {
    AllSettingsPage.FILTER.index -> MR.strings.action_filter
    AllSettingsPage.SORT.index -> MR.strings.action_sort
    else -> AYMR.strings.library_sheet_display_options
}

@Composable
internal fun LibraryFilterPage(
    count: ShownCount,
    searchActive: Boolean,
    filters: List<LibraryFilterItem>,
    trackers: List<LibraryFilterItem>,
    onReset: () -> Unit,
) {
    val summary = entryFilterSummary(
        count = count,
        chosenWords = filters.mapNotNull { it.word },
        downloadedOnly = filters.any { it.onToggle == null },
        range = null,
        searchActive = searchActive,
        activeTrackers = trackers.count { it.state != TriState.DISABLED },
    )
    EntryFilterHeader(
        summary = summary,
        allShown = AYMR.plurals.library_sheet_titles_all_shown,
        ofTotal = AYMR.plurals.library_sheet_of_titles,
        onReset = onReset,
        resetBelowFontScale = LIBRARY_RESET_BELOW_SCALE,
    )
    Spacer(Modifier.height(LibraryHeaderGap))
    Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
        filters.forEach { FilterItemRow(it) }
    }
    if (trackers.isNotEmpty()) {
        LibrarySheetSection(stringResource(AYMR.strings.all_trackers))
        Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
            trackers.forEach { FilterItemRow(it) }
        }
    }
}

@Composable
internal fun LibrarySheetSection(text: String) {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
    SettingsSectionLabel(text, spoken = true)
}

@Composable
private fun FilterItemRow(item: LibraryFilterItem) {
    if (item.onToggle == null) {
        SheetCheckRow(
            icon = item.shownIcon(),
            text = SheetRowText(
                item.offName,
                detail = stringResource(AYMR.strings.library_sheet_downloaded_locked),
            ),
            state = if (item.state == TriState.DISABLED) ToggleableState.Off else ToggleableState.On,
            otherTexts = emptyList(),
            onClick = null,
        )
        return
    }
    SheetFilterRow(
        icon = item.shownIcon(),
        offName = item.offName,
        onName = item.onName,
        oppositeName = item.oppositeName,
        state = item.state,
        onClick = item.onToggle,
    )
}

@Composable
internal fun <T> LibrarySortPage(
    firstTitle: String?,
    choices: List<SortChoice<T>>,
    selected: T,
    descending: Boolean,
    resetEnabled: Boolean,
    onReset: () -> Unit,
    onSelect: (T) -> Unit,
) {
    FilterHeader(
        count = firstTitle ?: rememberCountFormat().format(0),
        line = if (firstTitle != null) {
            stringResource(AYMR.strings.library_sheet_first_in_library)
        } else {
            stringResource(AYMR.strings.library_sheet_no_titles_to_show)
        },
        onReset = onReset,
        resetEnabled = resetEnabled,
        resetBelowFontScale = LIBRARY_RESET_BELOW_SCALE,
    )
    Spacer(Modifier.height(LibraryHeaderGap))
    SortChoiceList(
        label = stringResource(AYMR.strings.entry_sheet_sort_by),
        choices = choices,
        selected = selected,
        descending = descending,
        onSelect = onSelect,
    )
}

/** One sort of a library, with the order words of its kind. A second tap on the shuffle shuffles again. */
@Composable
internal fun <T> librarySortChoice(value: T, kind: LibrarySortKind, name: String, icon: ImageVector): SortChoice<T> {
    val shuffle = kind == LibrarySortKind.SHUFFLE
    return SortChoice(
        value = value,
        name = name,
        icon = icon,
        ascendingText = stringResource(librarySortOrderText(kind, descending = false)),
        descendingText = stringResource(librarySortOrderText(kind, descending = true)),
        actionLabel = stringResource(
            if (shuffle) {
                AYMR.strings.library_sheet_shuffle_again_action
            } else {
                AYMR.strings.entry_sheet_reverse_order
            },
        ),
        reversible = !shuffle,
    )
}
