package eu.kanade.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

internal data class SortChoice<T>(
    val value: T,
    val name: String,
    val icon: ImageVector,
    val ascendingText: String,
    val descendingText: String,
    val actionLabel: String,
    val reversible: Boolean = true,
)

/** One single choice in one column. [onSelect] also gets a tap on the chosen one. */
@Composable
internal fun <T> SortChoiceList(
    label: String,
    choices: List<SortChoice<T>>,
    selected: T,
    descending: Boolean,
    onSelect: (T) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
            .semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(SheetRowGap),
    ) {
        choices.forEach { choice ->
            key(choice.name) {
                val chosen = choice.value == selected
                val off = SheetRowText(choice.name)
                val ascending = choice.formText(choice.ascendingText, choice.reversible)
                val descendingText = choice.formText(choice.descendingText, choice.reversible)
                val shown = when {
                    !chosen -> off
                    descending -> descendingText
                    else -> ascending
                }
                SheetChoiceRow(
                    icon = SheetRowIcon(choice.icon),
                    text = shown,
                    chosen = chosen,
                    otherTexts = listOf(off, ascending, descendingText) - shown,
                    actionLabel = choice.actionLabel,
                    onClick = { onSelect(choice.value) },
                )
            }
        }
    }
}

@Composable
private fun <T> SortChoice<T>.formText(order: String, reversible: Boolean): SheetRowText {
    return if (reversible) {
        SheetRowText(
            name = name,
            detail = stringResource(AYMR.strings.library_sheet_tap_to_reverse, order),
            spokenDetail = order,
        )
    } else {
        SheetRowText(name = name, detail = order, spokenDetail = null)
    }
}

@Composable
private fun sortExampleChoices(): List<SortChoice<Int>> {
    val actionLabel = stringResource(AYMR.strings.entry_sheet_reverse_order)
    val oldest = stringResource(AYMR.strings.entry_sheet_oldest_first)
    val newest = stringResource(AYMR.strings.entry_sheet_newest_first)
    val fewest = stringResource(AYMR.strings.entry_sheet_fewest_first)
    val most = stringResource(AYMR.strings.entry_sheet_most_first)
    val shuffle = stringResource(AYMR.strings.library_sheet_shuffle_again)
    fun date(value: Int, name: String, icon: ImageVector) =
        SortChoice(value, name, icon, oldest, newest, actionLabel)
    fun count(value: Int, name: String, icon: ImageVector) =
        SortChoice(value, name, icon, fewest, most, actionLabel)
    return listOf(
        date(0, stringResource(MR.strings.action_sort_last_read), Icons.Outlined.Schedule),
        count(1, stringResource(MR.strings.action_sort_unread_count), Icons.Outlined.Visibility),
        date(2, stringResource(MR.strings.action_sort_latest_chapter), Icons.Outlined.NewReleases),
        date(3, stringResource(MR.strings.action_sort_chapter_fetch_date), Icons.Outlined.FileDownload),
        date(4, stringResource(AYMR.strings.library_sheet_sort_last_manga_update), Icons.Outlined.Update),
        SortChoice(
            value = 5,
            name = stringResource(AYMR.strings.entry_sheet_sort_name),
            icon = Icons.Outlined.SortByAlpha,
            ascendingText = stringResource(AYMR.strings.entry_sheet_a_to_z),
            descendingText = stringResource(AYMR.strings.entry_sheet_z_to_a),
            actionLabel = actionLabel,
        ),
        count(6, stringResource(MR.strings.action_sort_total), Icons.Outlined.BarChart),
        date(7, stringResource(MR.strings.action_sort_date_added), Icons.Outlined.CalendarToday),
        SortChoice(
            value = 8,
            name = stringResource(MR.strings.action_sort_tracker_score),
            icon = Icons.Outlined.StarOutline,
            ascendingText = stringResource(AYMR.strings.library_sheet_lowest_first),
            descendingText = stringResource(AYMR.strings.library_sheet_highest_first),
            actionLabel = actionLabel,
        ),
        SortChoice(
            value = 9,
            name = stringResource(MR.strings.action_sort_random),
            icon = Icons.Outlined.Shuffle,
            ascendingText = shuffle,
            descendingText = shuffle,
            actionLabel = stringResource(AYMR.strings.library_sheet_shuffle_again_action),
            reversible = false,
        ),
    )
}

@Composable
private fun SortExampleFrame(widthDp: Int, fontScale: Float, content: @Composable () -> Unit) {
    TachiyomiPreviewTheme {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density * 320f / widthDp, fontScale)) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                content()
            }
        }
    }
}

@Composable
private fun SortExample(widthDp: Int, fontScale: Float) {
    SortExampleFrame(widthDp, fontScale) {
        SortChoiceList(
            label = stringResource(AYMR.strings.entry_sheet_sort_by),
            choices = sortExampleChoices(),
            selected = 0,
            descending = true,
            onSelect = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun SortChoiceListPreview() {
    SortExample(widthDp = 411, fontScale = 1f)
}

@PreviewLightDark
@Composable
private fun SortChoiceListScale13Preview() {
    SortExample(widthDp = 320, fontScale = 1.3f)
}

@PreviewLightDark
@Composable
private fun SortChoiceListScale20Preview() {
    SortExample(widthDp = 320, fontScale = 2f)
}

private fun germanChoices() = listOf(
    SortChoice(0, "Hochladedatum", Icons.Outlined.CalendarToday, "Älteste zuerst", "Neueste zuerst", "Umkehren"),
    SortChoice(1, "Titel", Icons.Outlined.SortByAlpha, "A bis Z", "Z bis A", "Umkehren"),
)

@Composable
private fun GermanExample(fontScale: Float) {
    SortExampleFrame(widthDp = 320, fontScale = fontScale) {
        SortChoiceList(
            label = stringResource(AYMR.strings.entry_sheet_sort_by),
            choices = germanChoices(),
            selected = 0,
            descending = true,
            onSelect = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun SortChoiceListGerman320Preview() {
    GermanExample(fontScale = 1f)
}

@PreviewLightDark
@Composable
private fun SortChoiceListGerman320Scale20Preview() {
    GermanExample(fontScale = 2f)
}
