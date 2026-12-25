package eu.kanade.presentation.library.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.CoverBadge
import eu.kanade.presentation.components.CoverBadgeRows
import eu.kanade.presentation.components.LayoutTile
import eu.kanade.presentation.components.LayoutTiles
import eu.kanade.presentation.components.SheetLineHeader
import eu.kanade.presentation.components.SheetSlider
import eu.kanade.presentation.components.SheetSwitchRow
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

// The badge rows stay beside the card up to a larger text than on the entry sheets.
private const val BADGE_ROWS_BELOW_SCALE = 1.5f

@Composable
internal fun LibraryDisplayPage(
    libraryPreferences: LibraryPreferences,
    displayMode: LibraryDisplayMode,
    portraitColumns: Preference<Int>,
    landscapeColumns: Preference<Int>,
    unviewedName: String,
    covers: List<Any>,
    onSelectDisplayMode: (LibraryDisplayMode) -> Unit,
    onReset: () -> Unit,
) {
    val listSizePreference = remember(libraryPreferences) { libraryPreferences.libraryListSize() }
    val downloadedPreference = remember(libraryPreferences) { libraryPreferences.downloadBadge() }
    val unviewedPreference = remember(libraryPreferences) { libraryPreferences.unreadBadge() }
    val localPreference = remember(libraryPreferences) { libraryPreferences.localBadge() }
    val languagePreference = remember(libraryPreferences) { libraryPreferences.languageBadge() }
    val continuePreference = remember(libraryPreferences) { libraryPreferences.showContinueViewingButton() }
    val chipsPreference = remember(libraryPreferences) { libraryPreferences.categoryTabs() }
    val itemCountsPreference = remember(libraryPreferences) { libraryPreferences.categoryNumberOfItems() }

    val listSize by listSizePreference.collectAsStateWithLifecycle()
    val portrait by portraitColumns.collectAsStateWithLifecycle()
    val landscape by landscapeColumns.collectAsStateWithLifecycle()
    val downloaded by downloadedPreference.collectAsStateWithLifecycle()
    val unviewed by unviewedPreference.collectAsStateWithLifecycle()
    val local by localPreference.collectAsStateWithLifecycle()
    val language by languagePreference.collectAsStateWithLifecycle()
    val continueButton by continuePreference.collectAsStateWithLifecycle()
    val categoryChips by chipsPreference.collectAsStateWithLifecycle()
    val itemCounts by itemCountsPreference.collectAsStateWithLifecycle()
    val values = LibraryDisplayValues(
        layout = displayMode,
        listSize = listSize,
        portraitColumns = portrait,
        landscapeColumns = landscape,
        downloaded = downloaded,
        unviewed = unviewed,
        local = local,
        language = language,
        continueButton = continueButton,
        categoryChips = categoryChips,
        itemCounts = itemCounts,
    )

    val isList = displayMode == LibraryDisplayMode.List
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val sizePreference = when {
        isList -> listSizePreference
        isLandscape -> landscapeColumns
        else -> portraitColumns
    }
    val size = when {
        isList -> listSize
        isLandscape -> landscape
        else -> portrait
    }

    val layoutName = stringResource(libraryLayouts.first { it.mode == displayMode }.name)
    SheetLineHeader(
        text = when (librarySizeForm(displayMode, size)) {
            LibrarySizeForm.AUTOMATIC -> stringResource(AYMR.strings.library_sheet_automatic_size, layoutName)
            LibrarySizeForm.PER_ROW -> stringResource(AYMR.strings.library_sheet_per_row, layoutName, size)
            LibrarySizeForm.LIST_SIZE -> stringResource(AYMR.strings.library_sheet_list_size, layoutName, size)
        },
        onReset = onReset,
        resetEnabled = values != LibraryDisplayValues(),
    )
    LayoutTiles(
        label = stringResource(MR.strings.action_display_mode),
        tiles = libraryLayouts.map { LayoutTile(it.mode, stringResource(it.name), it.picture) },
        selected = displayMode,
        covers = covers,
        onSelect = onSelectDisplayMode,
        modifier = Modifier.padding(horizontal = 12.dp),
    )
    SheetSlider(
        label = if (isList) {
            stringResource(AYMR.strings.pref_library_rows)
        } else {
            stringResource(MR.strings.pref_library_columns)
        },
        valueText = if (size > 0) size.toString() else stringResource(MR.strings.label_auto),
        value = size,
        valueRange = if (isList) 0..12 else 0..10,
        onValueChange = sizePreference::set,
    )
    CoverBadgeRows(
        cover = covers.firstOrNull(),
        downloaded = CoverBadge(
            stringResource(MR.strings.label_downloaded),
            downloaded,
            downloadedPreference::set,
        ),
        unviewed = CoverBadge(unviewedName, unviewed, unviewedPreference::set),
        local = CoverBadge(stringResource(MR.strings.label_local), local, localPreference::set),
        language = CoverBadge(
            stringResource(MR.strings.action_display_language_badge),
            language,
            languagePreference::set,
        ),
        continueButton = CoverBadge(
            stringResource(AYMR.strings.entry_sheet_continue_button),
            continueButton,
            continuePreference::set,
        ),
        stackFontScale = BADGE_ROWS_BELOW_SCALE,
    )
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
    SheetSwitchRow(
        name = stringResource(AYMR.strings.library_sheet_category_chips),
        icon = Icons.AutoMirrored.Outlined.Label,
        checked = categoryChips,
        onToggle = { chipsPreference.set(!categoryChips) },
    )
    SheetSwitchRow(
        name = stringResource(AYMR.strings.library_sheet_item_counts),
        icon = Icons.Outlined.Tag,
        checked = itemCounts,
        onToggle = { itemCountsPreference.set(!itemCounts) },
    )
}
