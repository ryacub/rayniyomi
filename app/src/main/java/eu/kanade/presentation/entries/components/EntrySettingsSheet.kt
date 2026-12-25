package eu.kanade.presentation.entries.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.SideOrBelowRow
import eu.kanade.presentation.components.TabbedSettingsSheet
import eu.kanade.presentation.components.focusedBorder
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.i18n.stringResource

/** The episode, season and chapter settings sheet. The [footer] holds its actions. */
@Composable
internal fun EntrySettingsSheet(
    onDismissRequest: () -> Unit,
    tabTitles: ImmutableList<String>,
    footer: @Composable () -> Unit,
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
                forceBelow = LocalDensity.current.fontScale >= 1.3f,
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

/**
 * A Filter tab row for the old look of the episode, season and chapter sheets.
 * A null [onChange] disables the row, such as Downloaded while "Downloaded only" is on.
 */
@Composable
internal fun EntryFilterRow(
    label: String,
    state: TriState,
    onChange: ((TriState) -> Unit)?,
) {
    TriStateItem(label = label, state = state, onClick = onChange)
}
