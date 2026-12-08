package eu.kanade.presentation.library.all

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.DownloadsBadge
import eu.kanade.presentation.library.components.EntryComfortableGridItem
import eu.kanade.presentation.library.components.EntryCompactGridItem
import eu.kanade.presentation.library.components.EntryListItem
import eu.kanade.presentation.library.components.GlobalSearchItem
import eu.kanade.presentation.library.components.LanguageBadge
import eu.kanade.presentation.library.components.LazyLibraryGrid
import eu.kanade.presentation.library.components.LibraryCard
import eu.kanade.presentation.library.components.LibraryCardGrid
import eu.kanade.presentation.library.components.UnviewedBadge
import eu.kanade.presentation.library.components.globalSearchItem
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.CardOptions
import eu.kanade.tachiyomi.ui.library.all.badgeUnviewed
import eu.kanade.tachiyomi.ui.library.all.cover
import eu.kanade.tachiyomi.ui.library.all.downloadCount
import eu.kanade.tachiyomi.ui.library.all.isLocal
import eu.kanade.tachiyomi.ui.library.all.sourceLanguage
import eu.kanade.tachiyomi.ui.library.all.sourceName
import eu.kanade.tachiyomi.ui.library.all.title
import eu.kanade.tachiyomi.ui.library.all.toCardModel
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.util.plus

@Composable
fun AllLibraryPage(
    items: List<AllLibraryItem>,
    mode: LibraryDisplayMode,
    columnsPref: Int,
    listRows: Int,
    containerHeight: Int,
    options: CardOptions,
    selectedKeys: Set<String>,
    searchQuery: String?,
    hasActiveFilters: Boolean,
    contentPadding: PaddingValues,
    onClick: (AllLibraryItem) -> Unit,
    onLongClick: (AllLibraryItem) -> Unit,
    onClickContinue: ((AllLibraryItem) -> Unit)?,
    onGlobalSearchClicked: () -> Unit,
) {
    if (items.isEmpty()) {
        AllLibraryEmptyPage(searchQuery, hasActiveFilters, contentPadding, onGlobalSearchClicked)
        return
    }
    val inSelectionMode = selectedKeys.isNotEmpty()
    val continueFor = { item: AllLibraryItem ->
        if (onClickContinue != null && options.showContinue && item.unviewedCount > 0) {
            { onClickContinue(item) }
        } else {
            null
        }
    }

    when (mode) {
        LibraryDisplayMode.CardGrid -> LibraryCardGrid(
            items = items,
            columnsPref = columnsPref,
            itemKey = { it.key },
            contentPadding = contentPadding,
            leading = { globalSearchItem(searchQuery, onGlobalSearchClicked) },
        ) { item ->
            val model = remember(item, options) { item.toCardModel(options, item.sourceName) }
            val selected = item.key in selectedKeys
            LibraryCard(
                model = model,
                isSelected = selected,
                inSelectionMode = inSelectionMode,
                onClick = { onClick(item) },
                onLongClick = { onLongClick(item) },
                onClickContinue = continueFor(item),
            )
        }

        LibraryDisplayMode.CompactGrid, LibraryDisplayMode.CoverOnlyGrid,
        LibraryDisplayMode.ComfortableGrid,
        -> LazyLibraryGrid(
            modifier = Modifier.fillMaxSize(),
            columns = columnsPref,
            contentPadding = contentPadding,
        ) {
            globalSearchItem(searchQuery, onGlobalSearchClicked)
            items(
                items = items,
                key = { it.key },
                contentType = { "all_library_${mode.preferenceKey}_item" },
            ) { item ->
                val selected = item.key in selectedKeys
                val badgeStart: @Composable RowScope.() -> Unit = {
                    DownloadsBadge(count = item.downloadCount)
                    UnviewedBadge(count = item.badgeUnviewed)
                }
                val badgeEnd: @Composable RowScope.() -> Unit = {
                    LanguageBadge(isLocal = item.isLocal, sourceLanguage = item.sourceLanguage)
                }
                if (mode == LibraryDisplayMode.ComfortableGrid) {
                    EntryComfortableGridItem(
                        isSelected = selected,
                        inSelectionMode = inSelectionMode,
                        title = item.title,
                        coverData = item.cover,
                        coverBadgeStart = badgeStart,
                        coverBadgeEnd = badgeEnd,
                        onLongClick = { onLongClick(item) },
                        onClick = { onClick(item) },
                        onClickContinueViewing = continueFor(item),
                    )
                } else {
                    EntryCompactGridItem(
                        isSelected = selected,
                        inSelectionMode = inSelectionMode,
                        title = item.title.takeIf { mode == LibraryDisplayMode.CompactGrid },
                        coverData = item.cover,
                        coverBadgeStart = badgeStart,
                        coverBadgeEnd = badgeEnd,
                        onLongClick = { onLongClick(item) },
                        onClick = { onClick(item) },
                        onClickContinueViewing = continueFor(item),
                    )
                }
            }
        }

        LibraryDisplayMode.List -> FastScrollLazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding + PaddingValues(vertical = 8.dp),
        ) {
            item {
                if (!searchQuery.isNullOrEmpty()) {
                    GlobalSearchItem(
                        modifier = Modifier.fillMaxWidth(),
                        searchQuery = searchQuery,
                        onClick = onGlobalSearchClicked,
                    )
                }
            }
            items(
                items = items,
                key = { it.key },
                contentType = { "all_library_list_item" },
            ) { item ->
                EntryListItem(
                    isSelected = item.key in selectedKeys,
                    inSelectionMode = inSelectionMode,
                    title = item.title,
                    coverData = item.cover,
                    badge = {
                        DownloadsBadge(count = item.downloadCount)
                        UnviewedBadge(count = item.badgeUnviewed)
                        LanguageBadge(isLocal = item.isLocal, sourceLanguage = item.sourceLanguage)
                    },
                    onLongClick = { onLongClick(item) },
                    onClick = { onClick(item) },
                    onClickContinueViewing = continueFor(item),
                    rows = listRows,
                    containerHeight = containerHeight,
                )
            }
        }
    }
}

@Composable
private fun AllLibraryEmptyPage(
    searchQuery: String?,
    hasActiveFilters: Boolean,
    contentPadding: PaddingValues,
    onGlobalSearchClicked: () -> Unit,
) {
    val message = when {
        !searchQuery.isNullOrEmpty() -> MR.strings.no_results_found
        hasActiveFilters -> MR.strings.error_no_match
        else -> MR.strings.information_no_manga_category
    }
    Column(
        modifier = Modifier
            .padding(contentPadding + PaddingValues(8.dp))
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        if (!searchQuery.isNullOrEmpty()) {
            GlobalSearchItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally),
                searchQuery = searchQuery,
                onClick = onGlobalSearchClicked,
            )
        }
        EmptyScreen(stringRes = message, modifier = Modifier.weight(1f))
    }
}
