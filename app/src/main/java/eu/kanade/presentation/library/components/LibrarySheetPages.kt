package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.CoverStrip
import eu.kanade.presentation.components.CoverStripItem
import eu.kanade.presentation.components.FilterCheckRow
import eu.kanade.presentation.components.FilterCheckText
import eu.kanade.presentation.components.SettingsSectionLabel
import eu.kanade.presentation.components.SheetLineHeader
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.components.SortChoiceList
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entries.components.EntryFilterHeader
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.entryFilterSummary
import eu.kanade.presentation.entries.components.rememberCountFormat
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat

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
    )
    filters.forEach { FilterItemRow(it) }
    if (trackers.isNotEmpty()) {
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        SettingsSectionLabel(stringResource(AYMR.strings.all_trackers), spoken = true)
        trackers.forEach { FilterItemRow(it) }
    }
}

@Composable
private fun FilterItemRow(item: LibraryFilterItem) {
    val off = FilterCheckText(item.offName)
    val on = FilterCheckText(item.onName, stringResource(AYMR.strings.library_sheet_tap_again, item.oppositeName))
    val opposite = FilterCheckText(item.oppositeName, stringResource(AYMR.strings.library_sheet_tap_again_off))
    val text = when {
        item.onToggle == null -> {
            FilterCheckText(item.offName, stringResource(AYMR.strings.library_sheet_downloaded_locked))
        }
        item.state == TriState.ENABLED_IS -> on
        item.state == TriState.ENABLED_NOT -> opposite
        else -> off
    }
    FilterCheckRow(
        icon = item.icon,
        text = text,
        box = if (item.state == TriState.DISABLED) ToggleableState.Off else ToggleableState.On,
        otherTexts = if (item.onToggle == null) emptyList() else listOf(off, on, opposite) - text,
        onClick = item.onToggle,
    )
}

@Composable
internal fun <T> LibrarySortPage(
    strip: List<LibraryStripItem>,
    choices: List<SortChoice<T>>,
    selected: T,
    descending: Boolean,
    resetEnabled: Boolean,
    onReset: () -> Unit,
    onSelect: (T) -> Unit,
) {
    SheetLineHeader(
        text = stringResource(AYMR.strings.library_sheet_first_in_library),
        onReset = onReset,
        resetEnabled = resetEnabled,
    )
    if (strip.isNotEmpty()) {
        CoverStrip(strip.map { CoverStripItem(it.id, it.cover, it.title, sortReasonText(it.reason)) })
    }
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
        trailingIcon = if (shuffle) Icons.Outlined.Refresh else Icons.Outlined.SwapVert,
        readSecondLine = !shuffle,
    )
}

@Composable
internal fun sortReasonText(reason: SortReason): String = when (reason) {
    is SortReason.Date -> relativeDateText(reason.epochMillis)
    is SortReason.Unread -> countText(AYMR.plurals.library_sheet_unread, reason.count)
    is SortReason.Unseen -> countText(AYMR.plurals.library_sheet_unseen, reason.count)
    is SortReason.Chapters -> countText(MR.plurals.manga_num_chapters, reason.count)
    is SortReason.Episodes -> countText(AYMR.plurals.anime_num_episodes, reason.count)
    is SortReason.Score -> scoreText(reason.value)
    SortReason.None -> ""
}

@Composable
private fun countText(resource: PluralsResource, count: Long): String {
    return pluralStringResource(resource, count.toInt(), rememberCountFormat().format(count))
}

@Composable
private fun scoreText(score: Double): String {
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 } }
    return format.format(score)
}
