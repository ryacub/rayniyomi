package eu.kanade.presentation.entries.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.SideOrBelowRow
import eu.kanade.presentation.components.TabbedSettingsSheet
import eu.kanade.presentation.components.focusedBorder
import eu.kanade.presentation.library.components.LibrarySettingsHint
import eu.kanade.presentation.library.components.LibraryTriStateRow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The episode, season and chapter settings sheet. By default "Set as default" is a chip next to
 * the [title], and the footer names the entry the settings apply to, with Reset for sheets that
 * pass [onReset]. A sheet that passes its own [trailing] and [footer] draws its actions there.
 */
@Composable
internal fun EntrySettingsSheet(
    onDismissRequest: () -> Unit,
    title: String?,
    appliesTo: String?,
    tabTitles: ImmutableList<String>,
    onSetAsDefaultClick: () -> Unit,
    onReset: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = { SetAsDefaultChip(onClick = onSetAsDefaultClick) },
    footer: @Composable () -> Unit = { EntrySettingsFooter(appliesTo = appliesTo, onReset = onReset) },
    tabBadgeCounts: ImmutableList<Int?> = persistentListOf(),
    unselectedTabColor: Color = Color.Unspecified,
    fixedHeight: Boolean = false,
    coverPage: (@Composable () -> Unit)? = null,
    coverPageVisible: Boolean = false,
    onBack: (() -> Boolean)? = null,
    largeTextLayout: Boolean = false,
    content: @Composable (page: Int) -> Unit,
) {
    TabbedSettingsSheet(
        onDismissRequest = onDismissRequest,
        tabTitles = tabTitles,
        pagerState = rememberPagerState { tabTitles.size },
        title = title,
        trailing = trailing,
        footer = footer,
        tabBadgeCounts = tabBadgeCounts,
        unselectedTabColor = unselectedTabColor,
        fixedHeight = fixedHeight,
        coverPage = coverPage,
        coverPageVisible = coverPageVisible,
        onBack = onBack,
        largeTextLayout = largeTextLayout,
        content = content,
    )
}

@Composable
internal fun SetAsDefaultChip(onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(stringResource(MR.strings.set_chapter_settings_as_default)) },
    )
}

@Composable
internal fun EntrySettingsFooter(
    appliesTo: String?,
    onReset: (() -> Unit)?,
) {
    Column {
        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = SettingsItemsPaddings.Horizontal, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = appliesTo?.let { stringResource(AYMR.strings.settings_applies_to_only, it) }.orEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            if (onReset != null) {
                TextButton(onClick = onReset) {
                    Text(stringResource(MR.strings.action_reset))
                }
            }
        }
    }
}

@Composable
internal fun EntryOnlyForFooter(
    title: String?,
    onSetAsDefault: () -> Unit,
    onResetToDefaults: (() -> Unit)? = null,
) {
    Column {
        HorizontalDivider()
        if (onResetToDefaults != null) {
            OnlyForText(
                title = title,
                modifier = Modifier.padding(
                    start = SettingsItemsPaddings.Horizontal,
                    top = 12.dp,
                    end = SettingsItemsPaddings.Horizontal,
                ),
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FooterButton(
                    text = stringResource(AYMR.strings.entry_sheet_reset_to_defaults),
                    onClick = onResetToDefaults,
                )
                FooterButton(
                    text = stringResource(MR.strings.set_chapter_settings_as_default),
                    onClick = onSetAsDefault,
                )
            }
        } else {
            SideOrBelowRow(
                minStartWidth = 120.dp,
                belowIndent = 0.dp,
                forceBelow = LocalDensity.current.fontScale >= 1.3f,
                stretchEndBelow = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = SettingsItemsPaddings.Horizontal, end = 12.dp),
                start = { OnlyForText(title = title, modifier = Modifier.padding(vertical = 12.dp)) },
                end = {
                    FooterButton(
                        text = stringResource(MR.strings.set_chapter_settings_as_default),
                        onClick = onSetAsDefault,
                    )
                },
            )
        }
    }
}

@Composable
private fun OnlyForText(title: String?, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(AYMR.strings.entry_sheet_only_for, title.orEmpty()),
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun FooterButton(text: String, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    TextButton(
        onClick = onClick,
        border = focusedBorder(interactionSource),
        interactionSource = interactionSource,
    ) {
        Text(text)
    }
}

/** The hint under the Filter tab of the season sheet, drawn with the new look only. */
@Composable
internal fun EntryFilterHint(newUi: Boolean) {
    if (newUi) {
        LibrarySettingsHint(text = stringResource(AYMR.strings.library_filter_hint))
    }
}

/**
 * A Filter tab row for the season sheet, and for the old look of the episode and chapter sheets.
 * The entry settings callbacks take the next state, so the new-look season row passes
 * `state.next()`. A null [onChange] disables the row, such as Downloaded while "Downloaded only" is on.
 */
@Composable
internal fun EntryFilterRow(
    newUi: Boolean,
    label: String,
    state: TriState,
    onChange: ((TriState) -> Unit)?,
) {
    if (newUi) {
        LibraryTriStateRow(
            label = label,
            state = state,
            enabled = onChange != null,
            onClick = { onChange?.invoke(state.next()) },
        )
    } else {
        TriStateItem(label = label, state = state, onClick = onChange)
    }
}
