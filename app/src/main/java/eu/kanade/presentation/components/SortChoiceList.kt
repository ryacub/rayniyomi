package eu.kanade.presentation.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.ceil
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.onClick as semanticsOnClick

private const val ONE_COLUMN_FONT_SCALE = 1.8f
private val ColumnGap = 9.dp
private val RowGap = 4.dp
private val ChoicePadding = 9.dp
private val ChoiceVerticalPadding = 6.dp // The vertical padding of PillBox.
private val ChoiceIconSize = 20.dp
private val ChoiceIconGap = 8.dp // The gap of PillBox.
private val ArrowSize = 16.dp
private val ArrowGap = 4.dp
private val MinChoiceHeight = 54.dp

internal data class SortChoice<T>(
    val value: T,
    val name: String,
    val icon: ImageVector,
    val ascendingText: String,
    val descendingText: String,
    val actionLabel: String,
    val trailingIcon: ImageVector = Icons.Outlined.SwapVert,
    /** False when the action label already says the second line. */
    val readSecondLine: Boolean = true,
)

private data class SortChoiceGrid(val columns: Int, val rowHeights: List<Dp>)

/** One single choice in two equal columns. [onSelect] also gets a tap on the chosen one. */
@Composable
internal fun <T> SortChoiceList(
    label: String,
    choices: List<SortChoice<T>>,
    selected: T,
    descending: Boolean,
    onSelect: (T) -> Unit,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val nameStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
    val orderStyle = MaterialTheme.typography.bodySmall
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        val width = constraints.maxWidth
        val grid = remember(choices, width, density, measurer, nameStyle, orderStyle) {
            sortChoiceGrid(choices, width, density, measurer, nameStyle, orderStyle)
        }
        Column(
            modifier = Modifier.fillMaxWidth().selectableGroup().semantics { contentDescription = label },
            verticalArrangement = Arrangement.spacedBy(RowGap),
        ) {
            choices.chunked(grid.columns).forEachIndexed { index, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ColumnGap)) {
                    row.forEach { choice ->
                        key(choice.name) {
                            SortChoiceCell(
                                choice = choice,
                                chosen = choice.value == selected,
                                orderText = if (descending) choice.descendingText else choice.ascendingText,
                                nameStyle = nameStyle,
                                orderStyle = orderStyle,
                                minHeight = grid.rowHeights[index],
                                onClick = { onSelect(choice.value) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (row.size < grid.columns) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Measures every choice in its chosen form, so a choice never changes the columns or a row height. */
private fun sortChoiceGrid(
    choices: List<SortChoice<*>>,
    width: Int,
    density: Density,
    measurer: TextMeasurer,
    nameStyle: TextStyle,
    orderStyle: TextStyle,
): SortChoiceGrid = with(density) {
    val arrow = ArrowSize.roundToPx() + ArrowGap.roundToPx()
    val besideText = ChoicePadding.roundToPx() * 2 + ChoiceIconSize.roundToPx() + ChoiceIconGap.roundToPx()
    fun widestWord(text: String, style: TextStyle): Int =
        ceil(measurer.measure(text, style).multiParagraph.minIntrinsicWidth).toInt()
    fun height(text: String, style: TextStyle, maxWidth: Int): Int =
        measurer.measure(text, style, constraints = Constraints(maxWidth = maxWidth.coerceAtLeast(1))).size.height

    val widest = choices.maxOf { choice ->
        maxOf(
            widestWord(choice.name, nameStyle),
            widestWord(choice.ascendingText, orderStyle) + arrow,
            widestWord(choice.descendingText, orderStyle) + arrow,
        )
    }
    val half = (width - ColumnGap.roundToPx()) / 2
    val columns = if (fontScale < ONE_COLUMN_FONT_SCALE && widest <= half - besideText) 2 else 1
    val textWidth = (if (columns == 2) half else width) - besideText
    val rowHeights = choices.chunked(columns).map { row ->
        val needed = row.maxOf { choice ->
            ChoiceVerticalPadding.roundToPx() * 2 +
                height(choice.name, nameStyle, textWidth) +
                maxOf(
                    ArrowSize.roundToPx(),
                    height(choice.ascendingText, orderStyle, textWidth - arrow),
                    height(choice.descendingText, orderStyle, textWidth - arrow),
                )
        }
        maxOf(MinChoiceHeight.roundToPx(), needed).toDp()
    }
    SortChoiceGrid(columns, rowHeights)
}

@Composable
private fun SortChoiceCell(
    choice: SortChoice<*>,
    chosen: Boolean,
    orderText: String,
    nameStyle: TextStyle,
    orderStyle: TextStyle,
    minHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val action = Modifier
        .selectable(
            selected = chosen,
            interactionSource = interactionSource,
            indication = null,
            role = null,
            onClick = onClick,
        )
        .then(
            if (chosen) {
                Modifier.semantics { semanticsOnClick(label = choice.actionLabel, action = null) }
            } else {
                Modifier
            },
        )
    PillBox(
        interactionSource = interactionSource,
        filled = chosen,
        action = action,
        modifier = modifier,
        minHeight = minHeight,
        horizontalPadding = ChoicePadding,
    ) {
        Icon(
            imageVector = if (chosen) Icons.Outlined.Check else choice.icon,
            contentDescription = null,
            tint = if (chosen) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
            modifier = Modifier.size(ChoiceIconSize),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = choice.name,
                color = if (chosen) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                style = nameStyle,
            )
            if (chosen) {
                OrderLine(orderText, choice.trailingIcon, choice.readSecondLine, orderStyle)
            }
        }
    }
}

/** The order words, with the arrow after the last word. */
@Composable
private fun OrderLine(text: String, icon: ImageVector, readText: Boolean, style: TextStyle) {
    val color = MaterialTheme.colorScheme.onSecondaryContainer
    val textLayout = remember { arrayOfNulls<TextLayoutResult>(1) }
    Layout(
        content = {
            Text(
                text = text,
                modifier = if (readText) Modifier else Modifier.clearAndSetSemantics {},
                color = color,
                onTextLayout = { textLayout[0] = it },
                style = style,
            )
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(ArrowSize))
        },
    ) { (textMeasurable, iconMeasurable), constraints ->
        val gap = ArrowGap.roundToPx()
        val arrow = iconMeasurable.measure(Constraints())
        val words = textMeasurable.measure(
            Constraints(maxWidth = (constraints.maxWidth - arrow.width - gap).coerceAtLeast(0)),
        )
        val result = checkNotNull(textLayout[0]) { "The text is measured before the arrow is placed" }
        val last = result.lineCount - 1
        val lineEnd = if (layoutDirection == LayoutDirection.Rtl) {
            words.width - result.getLineLeft(last)
        } else {
            result.getLineRight(last)
        }
        val height = maxOf(words.height, arrow.height)
        val wordsY = (height - words.height) / 2
        val lineMiddle = (result.getLineTop(last) + result.getLineBottom(last)) / 2
        val arrowY = (wordsY + lineMiddle - arrow.height / 2f).roundToInt().coerceIn(0, height - arrow.height)
        layout(constraints.maxWidth, height) {
            words.placeRelative(0, wordsY)
            arrow.placeRelative(lineEnd.roundToInt() + gap, arrowY)
        }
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
            trailingIcon = Icons.Outlined.Refresh,
            readSecondLine = false,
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
    SortExample(widthDp = 390, fontScale = 1.3f)
}

@PreviewLightDark
@Composable
private fun SortChoiceListScale20Preview() {
    SortExample(widthDp = 411, fontScale = 2f)
}

@PreviewLightDark
@Composable
private fun SortChoiceListGerman320Preview() {
    val oldest = "Älteste zuerst"
    val newest = "Neueste zuerst"
    SortExampleFrame(widthDp = 320, fontScale = 1f) {
        SortChoiceList(
            label = stringResource(AYMR.strings.entry_sheet_sort_by),
            choices = listOf(
                SortChoice(0, "Hochladedatum", Icons.Outlined.CalendarToday, oldest, newest, "Umkehren"),
                SortChoice(1, "Titel", Icons.Outlined.SortByAlpha, "A bis Z", "Z bis A", "Umkehren"),
            ),
            selected = 0,
            descending = true,
            onSelect = {},
        )
    }
}
