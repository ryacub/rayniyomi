package eu.kanade.presentation.library.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.components.SelectionModeTransition
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.library.LibraryUpdateSummary
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.Pill
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active

@Composable
internal fun LibraryToolbar(
    hasActiveFilters: Boolean,
    selectedCount: Int,
    title: LibraryToolbarTitle,
    onClickUnselectAll: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
    onClickFilter: () -> Unit,
    onClickSearchHelp: () -> Unit,
    onClickRefresh: () -> Unit,
    onClickGlobalUpdate: () -> Unit,
    onClickOpenRandomEntry: () -> Unit,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    scrollBehavior: TopAppBarScrollBehavior?,
    navigateUp: (() -> Unit)? = null,
    updateProgress: LibraryToolbarProgress? = null,
    updateSummary: LibraryUpdateSummary? = null,
    onClickCancelUpdate: () -> Unit = {},
    onClickUpdateSummaryInfo: () -> Unit = {},
    onClickCloseUpdateSummary: () -> Unit = {},
    onClickLayout: (() -> Unit)? = null,
    layoutShowsList: Boolean = true,
    showFilterAction: Boolean = true,
) {
    Column {
        SelectionModeTransition(selectedCount) { count ->
            if (count > 0) {
                LibrarySelectionToolbar(
                    selectedCount = count,
                    onClickUnselectAll = onClickUnselectAll,
                    onClickSelectAll = onClickSelectAll,
                    onClickInvertSelection = onClickInvertSelection,
                )
            } else {
                LibraryRegularToolbar(
                    title = title,
                    hasFilters = hasActiveFilters,
                    searchQuery = searchQuery,
                    onSearchQueryChange = onSearchQueryChange,
                    onClickFilter = onClickFilter,
                    onClickSearchHelp = onClickSearchHelp,
                    onClickRefresh = onClickRefresh,
                    onClickGlobalUpdate = onClickGlobalUpdate,
                    onClickOpenRandomEntry = onClickOpenRandomEntry,
                    scrollBehavior = scrollBehavior,
                    navigateUp = navigateUp,
                    onClickLayout = onClickLayout,
                    layoutShowsList = layoutShowsList,
                    showFilterAction = showFilterAction,
                )
            }
        }
        if (updateProgress != null) {
            LibraryUpdateProgressRow(
                progress = updateProgress,
                onClickCancelUpdate = onClickCancelUpdate,
            )
        } else if (updateSummary != null) {
            LibraryUpdateSummaryRow(
                summary = updateSummary,
                onClickInfo = onClickUpdateSummaryInfo,
                onClickClose = onClickCloseUpdateSummary,
            )
        }
    }
}

@Composable
private fun LibraryRegularToolbar(
    title: LibraryToolbarTitle,
    hasFilters: Boolean,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    onClickFilter: () -> Unit,
    onClickSearchHelp: () -> Unit,
    onClickRefresh: () -> Unit,
    onClickGlobalUpdate: () -> Unit,
    onClickOpenRandomEntry: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior?,
    navigateUp: (() -> Unit)?,
    onClickLayout: (() -> Unit)?,
    layoutShowsList: Boolean,
    showFilterAction: Boolean,
) {
    val pillAlpha = if (isSystemInDarkTheme()) 0.12f else 0.08f
    SearchToolbar(
        titleContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title.text,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, false),
                    overflow = TextOverflow.Ellipsis,
                )
                if (title.numberOfEntries != null) {
                    Pill(
                        text = "${title.numberOfEntries}",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = pillAlpha),
                        fontSize = 14.sp,
                    )
                }
            }
        },
        searchQuery = searchQuery,
        onChangeSearchQuery = onSearchQueryChange,
        actions = {
            val filterTint = if (hasFilters) MaterialTheme.colorScheme.active else LocalContentColor.current
            AppBarActions(
                listOfNotNull(
                    onClickLayout?.let {
                        AppBar.Action(
                            title = stringResource(
                                if (layoutShowsList) {
                                    AYMR.strings.all_switch_to_list
                                } else {
                                    AYMR.strings.all_switch_to_grid
                                },
                            ),
                            icon = if (layoutShowsList) {
                                Icons.AutoMirrored.Outlined.ViewList
                            } else {
                                Icons.Outlined.GridView
                            },
                            onClick = it,
                        )
                    },
                    AppBar.Action(
                        title = stringResource(MR.strings.action_filter),
                        icon = Icons.Outlined.FilterList,
                        iconTint = filterTint,
                        onClick = onClickFilter,
                    ).takeIf { showFilterAction },
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.action_update_library),
                        onClick = onClickGlobalUpdate,
                    ),
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.action_library_search_help),
                        onClick = onClickSearchHelp,
                    ),
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.action_update_category),
                        onClick = onClickRefresh,
                    ),
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.action_open_random_manga),
                        onClick = onClickOpenRandomEntry,
                    ),
                ).toImmutableList(),
            )
        },
        scrollBehavior = scrollBehavior,
        navigateUp = navigateUp,
    )
}

@Composable
private fun LibrarySelectionToolbar(
    selectedCount: Int,
    onClickUnselectAll: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
) {
    AppBar(
        titleContent = { Text(text = "$selectedCount") },
        actions = {
            AppBarActions(
                persistentListOf(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_all),
                        icon = Icons.Outlined.SelectAll,
                        onClick = onClickSelectAll,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_inverse),
                        icon = Icons.Outlined.FlipToBack,
                        onClick = onClickInvertSelection,
                    ),
                ),
            )
        },
        isActionMode = true,
        onCancelActionMode = onClickUnselectAll,
    )
}

@Immutable
data class LibraryToolbarTitle(
    val text: String,
    val numberOfEntries: Int? = null,
)

@Composable
private fun LibraryToolbarPreview(newInterface: Boolean) {
    TachiyomiPreviewTheme {
        Surface {
            LibraryToolbar(
                hasActiveFilters = false,
                selectedCount = 0,
                title = LibraryToolbarTitle("Library"),
                onClickUnselectAll = {},
                onClickSelectAll = {},
                onClickInvertSelection = {},
                onClickFilter = {},
                onClickSearchHelp = {},
                onClickRefresh = {},
                onClickGlobalUpdate = {},
                onClickOpenRandomEntry = {},
                searchQuery = null,
                onSearchQueryChange = {},
                scrollBehavior = null,
                onClickLayout = if (newInterface) ({}) else null,
                layoutShowsList = true,
                showFilterAction = !newInterface,
            )
        }
    }
}

@BoardWidthPreview
@Composable
private fun LibraryToolbarNewInterfacePreview() = LibraryToolbarPreview(newInterface = true)

@BoardWidthPreview
@Composable
private fun LibraryToolbarOldInterfacePreview() = LibraryToolbarPreview(newInterface = false)
