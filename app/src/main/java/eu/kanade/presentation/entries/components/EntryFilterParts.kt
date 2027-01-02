package eu.kanade.presentation.entries.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.state.ToggleableState
import androidx.core.text.BidiFormatter
import androidx.core.text.TextDirectionHeuristicsCompat
import dev.icerock.moko.resources.PluralsResource
import eu.kanade.presentation.components.FilterHeader
import eu.kanade.presentation.components.NumberRangePage
import eu.kanade.presentation.components.NumberRangeRow
import eu.kanade.presentation.components.RangeBlock
import eu.kanade.presentation.components.RangeDraft
import eu.kanade.presentation.components.SheetCheckRow
import eu.kanade.presentation.components.SheetFilterRow
import eu.kanade.presentation.components.SheetRowIcon
import eu.kanade.presentation.components.SheetRowText
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat

internal enum class EntryKind { EPISODE, CHAPTER }

@Composable
internal fun rememberCountFormat(): NumberFormat {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { NumberFormat.getIntegerInstance(locale) }
}

@Composable
internal fun rememberItemNumberFormat(): NumberFormat {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 3 } }
}

@Composable
internal fun rangeText(range: EntryNumberRange?): String {
    val format = rememberCountFormat()
    val from = range?.from?.let { format.format(it) }
    val to = range?.to?.let { format.format(it) }
    return when {
        from != null && to != null -> {
            // Without this, a right-to-left layout can show the two numbers in reverse order.
            val text = stringResource(AYMR.strings.entry_sheet_range_between, from, to)
            BidiFormatter.getInstance(LocalConfiguration.current.locales[0])
                .unicodeWrap(text, TextDirectionHeuristicsCompat.LTR)
        }
        from != null -> stringResource(AYMR.strings.entry_sheet_range_from, from)
        to != null -> stringResource(AYMR.strings.entry_sheet_range_up_to, to)
        else -> stringResource(MR.strings.all)
    }
}

@Composable
internal fun EntryFilterHeader(kind: EntryKind, summary: EntryFilterSummary, onReset: () -> Unit) {
    val isEpisode = kind == EntryKind.EPISODE
    EntryFilterHeader(
        summary = summary,
        allShown = if (isEpisode) {
            AYMR.plurals.entry_sheet_episodes_all_shown
        } else {
            AYMR.plurals.entry_sheet_chapters_all_shown
        },
        ofTotal = if (isEpisode) AYMR.plurals.entry_sheet_of_episodes else AYMR.plurals.entry_sheet_of_chapters,
        onReset = onReset,
    )
}

@Composable
internal fun EntryFilterHeader(
    summary: EntryFilterSummary,
    allShown: PluralsResource,
    ofTotal: PluralsResource,
    onReset: () -> Unit,
    resetBelowFontScale: Float = 1.3f,
) {
    val format = rememberCountFormat()
    FilterHeader(
        count = format.format(summary.shown),
        line = when (val line = summary.line) {
            is FilterHeaderLine.NoneMatches -> stringResource(
                AYMR.strings.entry_sheet_none_match,
                stringResource(line.first),
                stringResource(line.second),
            )
            FilterHeaderLine.DownloadedOnly -> stringResource(AYMR.strings.entry_sheet_downloaded_only)
            is FilterHeaderLine.ScanlatorsHidden -> pluralStringResource(
                AYMR.plurals.entry_sheet_chapters_scanlators_hidden,
                line.count,
                format.format(line.count),
            )
            FilterHeaderLine.AllShown -> pluralStringResource(allShown, summary.shown)
            FilterHeaderLine.OfTotal -> pluralStringResource(ofTotal, summary.total, format.format(summary.total))
        },
        onReset = onReset,
        resetEnabled = summary.resetEnabled,
        resetBelowFontScale = resetBelowFontScale,
    )
}

@Composable
internal fun EntryRangeRow(
    kind: EntryKind,
    summary: EntryFilterSummary,
    onOpen: () -> Unit,
    onClear: () -> Unit,
) {
    if (!summary.showRangeRow) return
    NumberRangeRow(
        name = rangeName(kind),
        value = rangeText(summary.range),
        active = summary.range != null,
        onOpen = onOpen,
        onClear = onClear,
    )
}

@Composable
internal fun EntryRangePage(
    kind: EntryKind,
    rows: RangeRows,
    draft: RangeDraft,
    onDraftChange: (RangeDraft) -> Unit,
    onClose: () -> Unit,
    onRangeChanged: (EntryNumberRange?) -> Unit,
) {
    val isEpisode = kind == EntryKind.EPISODE
    val preview = remember(rows, draft) { rangePreview(rows, draft.toRange()) }
    val blocks = remember(rows) { rangeBlocks(rows.all) }
    fun close(range: EntryNumberRange?) {
        onRangeChanged(range)
        onClose()
    }
    NumberRangePage(
        title = rangeName(kind),
        draft = draft,
        onDraftChange = onDraftChange,
        blocks = blocks.map { RangeBlock(label = rangeText(it), range = it) }.toImmutableList(),
        partLabel = stringResource(
            when (preview.label) {
                RangePartLabel.NONE_IN_RANGE -> if (isEpisode) {
                    AYMR.strings.entry_sheet_no_episodes_in_range
                } else {
                    AYMR.strings.entry_sheet_no_chapters_in_range
                }
                RangePartLabel.HIDDEN_BY_FILTERS -> AYMR.strings.entry_sheet_range_hidden
                RangePartLabel.PICK_A_PART -> AYMR.strings.entry_sheet_range_or_part
            },
        ),
        buttonText = if (preview.count == 0) {
            stringResource(
                if (isEpisode) {
                    AYMR.strings.entry_sheet_no_episodes_to_show
                } else {
                    AYMR.strings.entry_sheet_no_chapters_to_show
                },
            )
        } else {
            pluralStringResource(
                if (isEpisode) AYMR.plurals.entry_sheet_show_episodes else AYMR.plurals.entry_sheet_show_chapters,
                preview.count,
                rememberCountFormat().format(preview.count),
            )
        },
        buttonEnabled = preview.count > 0,
        onBack = onClose,
        onClear = { close(null) },
        onApply = { close(draft.toRange()) },
    )
}

@Composable
private fun rangeName(kind: EntryKind): String = when (kind) {
    EntryKind.EPISODE -> stringResource(AYMR.strings.episodes)
    EntryKind.CHAPTER -> stringResource(MR.strings.chapters)
}

internal fun nextFilterState(state: TriState): TriState = when (state) {
    TriState.DISABLED -> TriState.ENABLED_IS
    TriState.ENABLED_IS -> TriState.ENABLED_NOT
    TriState.ENABLED_NOT -> TriState.DISABLED
}

@Composable
internal fun EntryStateRow(
    name: String,
    oppositeName: String,
    icon: SheetRowIcon,
    oppositeIcon: SheetRowIcon,
    state: TriState,
    onChange: ((TriState) -> Unit)?,
) {
    if (onChange == null) {
        SheetCheckRow(
            icon = SheetRowIcon(Icons.Outlined.Lock),
            text = SheetRowText(name, stringResource(AYMR.strings.library_sheet_downloaded_locked)),
            state = if (state == TriState.DISABLED) ToggleableState.Off else ToggleableState.On,
            otherTexts = emptyList(),
            onClick = null,
        )
    } else {
        SheetFilterRow(
            icon = icon,
            offName = name,
            onName = name,
            oppositeName = oppositeName,
            state = state,
            onClick = { onChange(nextFilterState(state)) },
            oppositeIcon = oppositeIcon,
        )
    }
}
