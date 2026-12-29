package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.CoverStrip
import eu.kanade.presentation.components.CoverStripItem
import eu.kanade.presentation.components.FilterRow3
import eu.kanade.presentation.components.SettingsSectionLabel
import eu.kanade.presentation.components.SheetLineHeader
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.components.SortChoiceList
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entries.components.ShownCount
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

/** One filter row. A null [onStateChange] locks the row. */
internal data class LibraryFilterItem(
    val name: String,
    val icon: ImageVector,
    val state: TriState,
    val onStateChange: ((TriState) -> Unit)?,
)

@Composable
internal fun LibraryFilterPage(
    count: ShownCount,
    filters: List<LibraryFilterItem>,
    trackers: List<LibraryFilterItem>,
    onReset: () -> Unit,
) {
    SheetLineHeader(
        text = stringResource(AYMR.strings.library_sheet_titles_shown, count.shown, count.total),
        onReset = onReset,
    )
    val tracked = stringResource(MR.strings.action_filter_tracked)
    if (trackers.size > 1) {
        filters.forEach { FilterItemRow(it) }
        Spacer(Modifier.height(8.dp))
        SettingsSectionLabel(tracked)
        trackers.forEach { FilterItemRow(it) }
    } else {
        (filters + trackers.map { it.copy(name = tracked) }).forEach { FilterItemRow(it) }
    }
}

@Composable
private fun FilterItemRow(item: LibraryFilterItem) {
    FilterRow3(icon = item.icon, name = item.name, state = item.state, onStateChange = item.onStateChange)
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
