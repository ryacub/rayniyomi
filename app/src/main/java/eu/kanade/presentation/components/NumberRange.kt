package eu.kanade.presentation.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

private const val MAX_RANGE_DIGITS = 9
private const val BLOCKS_PER_LINE = 3
private val RowShape = RoundedCornerShape(27.dp)

internal data class RangeDraft(val from: String = "", val to: String = "") {
    fun toRange(): EntryNumberRange? = EntryNumberRange.of(from.toIntOrNull(), to.toIntOrNull())
}

internal fun EntryNumberRange?.toDraft() =
    RangeDraft(from = this?.from?.toString().orEmpty(), to = this?.to?.toString().orEmpty())

/** A null draft is an empty list, which the saver does not store. */
internal val RangeDraftSaver: Saver<RangeDraft?, Any> = listSaver(
    save = { draft -> draft?.let { listOf(it.from, it.to) }.orEmpty() },
    restore = { (from, to) -> RangeDraft(from, to) },
)

internal fun rangeDigits(text: String): String = text
    .map { Character.digit(it, 10) }
    .filter { it >= 0 }
    .take(MAX_RANGE_DIGITS)
    .joinToString("")

internal data class RangeBlock(val label: String, val range: EntryNumberRange)

@Composable
internal fun NumberRangeRow(
    name: String,
    value: String,
    active: Boolean,
    onOpen: () -> Unit,
    onClear: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val detailColor = if (active) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .background(if (active) colorScheme.secondaryContainer else Color.Transparent, RowShape)
            .then(
                when {
                    focused -> Modifier.border(2.dp, colorScheme.primary, RowShape)
                    active -> Modifier.border(1.dp, colorScheme.primary, RowShape)
                    else -> Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 54.dp)
                .clip(RowShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onOpen,
                )
                .semantics {
                    contentDescription = name
                    stateDescription = value
                }
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (active) Icons.Outlined.Check else Icons.Outlined.Tag,
                contentDescription = null,
                tint = detailColor,
                modifier = Modifier.size(20.dp),
            )
            RangeRowText(
                name = name,
                value = value,
                nameColor = if (active) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                valueColor = detailColor,
                modifier = Modifier.weight(1f),
            )
            if (!active) {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = detailColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (active) {
            IconButton(onClick = onClear, modifier = Modifier.size(48.dp).focusRing(CircleShape)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(AYMR.strings.entry_sheet_range_clear),
                    tint = detailColor,
                )
            }
        }
    }
}

@Composable
private fun RangeRowText(
    name: String,
    value: String,
    nameColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val style = MaterialTheme.typography.bodyMedium
    if (isLargeTextSheet()) {
        Column(modifier) {
            Text(text = name, color = nameColor, style = style)
            Text(text = value, color = valueColor, style = style)
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = name, color = nameColor, style = style, modifier = Modifier.weight(1f))
            Text(text = value, color = valueColor, style = style)
        }
    }
}

/** Edits a range before it applies. Only the button, which never scrolls away, calls [onApply]. */
@Composable
internal fun NumberRangePage(
    title: String,
    draft: RangeDraft,
    onDraftChange: (RangeDraft) -> Unit,
    blocks: ImmutableList<RangeBlock>,
    partLabel: String,
    buttonText: String,
    buttonEnabled: Boolean,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onApply: () -> Unit,
) {
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            RangePageTitleRow(title = title, onBack = onBack, onClear = onClear)
            RangeFields(draft = draft, onDraftChange = onDraftChange)
            Text(
                text = partLabel,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleSmall,
            )
            RangeBlocks(blocks = blocks, chosen = draft.toRange(), onChoose = { onDraftChange(it.toDraft()) })
        }
        // The ring has the button color, so a gap separates the two.
        Button(
            onClick = onApply,
            enabled = buttonEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .focusRing(CircleShape)
                .padding(4.dp)
                .heightIn(min = 52.dp),
        ) {
            Text(text = buttonText, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun RangePageTitleRow(title: String, onBack: () -> Unit, onClear: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp).focusRing(CircleShape)) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(MR.strings.action_bar_up_description),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium,
        )
        val interactionSource = remember { MutableInteractionSource() }
        TextButton(
            onClick = onClear,
            border = focusedBorder(interactionSource),
            interactionSource = interactionSource,
        ) {
            Text(stringResource(AYMR.strings.browse_recent_searches_clear))
        }
    }
}

@Composable
private fun RangeFields(draft: RangeDraft, onDraftChange: (RangeDraft) -> Unit) {
    val from: @Composable (Modifier) -> Unit = { modifier ->
        RangeField(
            label = stringResource(AYMR.strings.entry_sheet_range_from_label),
            value = draft.from,
            onValueChange = { onDraftChange(draft.copy(from = it)) },
            imeAction = ImeAction.Next,
            modifier = modifier,
        )
    }
    val to: @Composable (Modifier) -> Unit = { modifier ->
        RangeField(
            label = stringResource(AYMR.strings.entry_sheet_range_to_label),
            value = draft.to,
            onValueChange = { onDraftChange(draft.copy(to = it)) },
            imeAction = ImeAction.Done,
            modifier = modifier,
        )
    }
    val padding = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
    if (isLargeTextSheet()) {
        Column(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            from(Modifier.fillMaxWidth())
            to(Modifier.fillMaxWidth())
        }
    } else {
        Row(padding, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            from(Modifier.weight(1f))
            to(Modifier.weight(1f))
        }
    }
}

@Composable
private fun RangeField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            modifier = Modifier.clearAndSetSemantics {},
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(rangeDigits(it)) },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = label },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
            singleLine = true,
        )
    }
}

@Composable
private fun RangeBlocks(
    blocks: ImmutableList<RangeBlock>,
    chosen: EntryNumberRange?,
    onChoose: (EntryNumberRange) -> Unit,
) {
    val perLine = if (isLargeTextSheet()) 1 else BLOCKS_PER_LINE
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        blocks.chunked(perLine).forEach { line ->
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                line.forEach { block ->
                    RangeBlockButton(
                        label = block.label,
                        selected = block.range == chosen,
                        onClick = { onChoose(block.range) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                repeat(perLine - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RangeBlockButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val (borderWidth, borderColor) = when {
        focused -> 2.dp to colorScheme.primary
        selected -> 1.dp to colorScheme.primary
        else -> 1.dp to colorScheme.outlineVariant
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .clip(CircleShape)
                .border(borderWidth, borderColor, CircleShape)
                .background(if (selected) colorScheme.secondaryContainer else Color.Transparent)
                .indication(interactionSource, LocalIndication.current),
        )
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            color = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}
