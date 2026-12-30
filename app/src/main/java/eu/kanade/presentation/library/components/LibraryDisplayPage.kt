package eu.kanade.presentation.library.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.CoverBadge
import eu.kanade.presentation.components.CoverBadgeStrip
import eu.kanade.presentation.components.FilterHeader
import eu.kanade.presentation.components.LayoutTile
import eu.kanade.presentation.components.LayoutTileVerticalPadding
import eu.kanade.presentation.components.LayoutTiles
import eu.kanade.presentation.components.SheetRowGap
import eu.kanade.presentation.components.SheetRowIcon
import eu.kanade.presentation.components.SheetSlider
import eu.kanade.presentation.components.SheetToggleRow
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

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
    val sizeText = when (librarySizeForm(displayMode, size)) {
        LibrarySizeForm.AUTOMATIC -> stringResource(AYMR.strings.library_sheet_automatic_size)
        LibrarySizeForm.PER_ROW -> stringResource(AYMR.strings.library_sheet_per_row, size)
        LibrarySizeForm.LIST_SIZE -> stringResource(AYMR.strings.library_sheet_list_size, size)
    }
    FilterHeader(
        count = layoutName,
        line = sizeText,
        onReset = onReset,
        resetEnabled = values != LibraryDisplayValues(),
        resetBelowFontScale = LIBRARY_RESET_BELOW_SCALE,
    )
    // A tile has its own space above the outline.
    Spacer(Modifier.height(LibraryHeaderGap - LayoutTileVerticalPadding))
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
    val downloadedBadge = CoverBadge(
        stringResource(MR.strings.label_downloaded),
        downloaded,
        downloadedPreference::set,
    )
    val unviewedBadge = CoverBadge(unviewedName, unviewed, unviewedPreference::set)
    val localBadge = CoverBadge(stringResource(MR.strings.label_local), local, localPreference::set)
    val languageBadge = CoverBadge(
        stringResource(MR.strings.action_display_language_badge),
        language,
        languagePreference::set,
    )
    val continueBadge = CoverBadge(
        stringResource(AYMR.strings.entry_sheet_continue_button),
        continueButton,
        continuePreference::set,
    )
    LibrarySheetSection(stringResource(AYMR.strings.library_sheet_on_covers))
    CoverBadgeStrip(
        covers = covers,
        downloaded = downloadedBadge,
        unviewed = unviewedBadge,
        local = localBadge,
        language = languageBadge,
        continueButton = continueBadge,
    )
    Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
        SheetToggleRow(
            icon = SheetRowIcon(Icons.Outlined.FileDownload),
            name = downloadedBadge.name,
            checked = downloadedBadge.shown,
            onToggle = { downloadedBadge.onChange(!downloadedBadge.shown) },
        )
        SheetToggleRow(
            icon = SheetRowIcon(Icons.Outlined.Visibility),
            name = unviewedBadge.name,
            checked = unviewedBadge.shown,
            onToggle = { unviewedBadge.onChange(!unviewedBadge.shown) },
        )
        SheetToggleRow(
            icon = SheetRowIcon(Icons.Outlined.Storage),
            name = localBadge.name,
            checked = localBadge.shown,
            onToggle = { localBadge.onChange(!localBadge.shown) },
        )
        SheetToggleRow(
            icon = SheetRowIcon(Icons.Outlined.Language),
            name = languageBadge.name,
            checked = languageBadge.shown,
            onToggle = { languageBadge.onChange(!languageBadge.shown) },
        )
        SheetToggleRow(
            icon = SheetRowIcon(Icons.Outlined.PlayArrow),
            name = continueBadge.name,
            checked = continueBadge.shown,
            onToggle = { continueBadge.onChange(!continueBadge.shown) },
        )
    }
    LibrarySheetSection(stringResource(AYMR.strings.library_sheet_on_library_page))
    Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
        SheetToggleRow(
            icon = SheetRowIcon(Icons.AutoMirrored.Outlined.Label),
            name = stringResource(AYMR.strings.library_sheet_category_chips),
            checked = categoryChips,
            onToggle = { chipsPreference.set(!categoryChips) },
        )
        SheetToggleRow(
            icon = SheetRowIcon(Icons.Outlined.Tag),
            name = stringResource(AYMR.strings.library_sheet_item_counts),
            checked = itemCounts,
            onToggle = { itemCountsPreference.set(!itemCounts) },
        )
    }
}
