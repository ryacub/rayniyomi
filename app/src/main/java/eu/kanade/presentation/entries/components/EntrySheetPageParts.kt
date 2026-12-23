package eu.kanade.presentation.entries.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.ConnectedPair
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.components.TabbedSettingsSheetContent
import eu.kanade.presentation.components.focusedBorder
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.theme.cover.CoverThemeColorUtils
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun EntrySheetPageColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .padding(vertical = TabbedDialogPaddings.Vertical)
            .verticalScroll(rememberScrollState()),
        content = content,
    )
}

@Composable
internal fun EntryShownHeader(text: String, onReset: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = SettingsItemsPaddings.Horizontal, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
        )
        val interactionSource = remember { MutableInteractionSource() }
        TextButton(
            onClick = onReset,
            border = focusedBorder(interactionSource),
            interactionSource = interactionSource,
        ) {
            Text(stringResource(MR.strings.action_reset))
        }
    }
}

@Composable
internal fun EntryOrderPair(
    kind: EntrySortKind,
    sortDescending: Boolean,
    highestNumber: String,
    onFlip: () -> Unit,
) {
    val (first, second) = when (kind) {
        EntrySortKind.SOURCE -> Pair(
            stringResource(AYMR.strings.entry_sheet_first_to_last),
            stringResource(AYMR.strings.entry_sheet_last_to_first),
        )
        EntrySortKind.NUMBER -> Pair(
            stringResource(AYMR.strings.entry_sheet_number_ascending, highestNumber),
            stringResource(AYMR.strings.entry_sheet_number_descending, highestNumber),
        )
        EntrySortKind.DATE -> Pair(
            stringResource(AYMR.strings.entry_sheet_newest_first),
            stringResource(AYMR.strings.entry_sheet_oldest_first),
        )
        EntrySortKind.NAME -> Pair(
            stringResource(AYMR.strings.entry_sheet_a_to_z),
            stringResource(AYMR.strings.entry_sheet_z_to_a),
        )
    }
    ConnectedPair(
        label = stringResource(AYMR.strings.entry_sheet_order),
        first = first,
        second = second,
        firstSelected = isFirstOrderSelected(kind, sortDescending),
        onSelect = { onFlip() },
    )
}

@Composable
internal fun EntrySheetPreviewFrame(
    page: Int,
    title: String,
    activeFilters: Int,
    onResetToDefaults: (() -> Unit)? = null,
    fontScale: Float = 1f,
    lowContrastCover: Boolean = false,
    content: @Composable (Int) -> Unit,
) {
    TachiyomiPreviewTheme {
        val appScheme = MaterialTheme.colorScheme
        val isDark = isSystemInDarkTheme()
        val scheme = if (lowContrastCover) {
            val tokens = CoverThemeColorUtils.buildTokens(seed = appScheme.surfaceContainer, isDark = isDark)
            entrySheetScheme(appScheme, tokens.applyTo(appScheme), isDark)
        } else {
            appScheme
        }
        val density = LocalDensity.current
        MaterialTheme(
            colorScheme = scheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
        ) {
            // The preview is 320 dp wide, and the sheet is designed for 411 dp.
            CompositionLocalProvider(LocalDensity provides Density(density.density * 320f / 411f, fontScale)) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column {
                        TabbedSettingsSheetContent(
                            tabTitles = persistentListOf(
                                stringResource(MR.strings.action_filter),
                                stringResource(MR.strings.action_sort),
                                stringResource(MR.strings.action_display),
                            ),
                            pagerState = rememberPagerState(initialPage = page) { 3 },
                            hasFooter = true,
                            tabBadgeCounts = persistentListOf(activeFilters, null, null),
                            unselectedTabColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            fixedHeight = true,
                            content = content,
                        )
                        EntryOnlyForFooter(
                            title = title,
                            onSetAsDefault = {},
                            onResetToDefaults = onResetToDefaults,
                        )
                    }
                }
            }
        }
    }
}
