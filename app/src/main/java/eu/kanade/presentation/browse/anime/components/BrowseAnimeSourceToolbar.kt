package eu.kanade.presentation.browse.anime.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import eu.kanade.presentation.browse.BrowseSourceDesignToolbar
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.components.RadioMenuItem
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.ConfigurableAnimeSource
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.entries.anime.LocalAnimeSource

@Composable
fun BrowseAnimeSourceToolbar(
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    source: AnimeSource?,
    displayMode: LibraryDisplayMode,
    onDisplayModeChange: (LibraryDisplayMode) -> Unit,
    navigateUp: () -> Unit,
    onWebViewClick: () -> Unit,
    onHelpClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSearch: (String) -> Unit,
    newUi: Boolean = false,
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    val title = source?.name
    val isLocalSource = source is LocalAnimeSource
    val isConfigurableSource = source is ConfigurableAnimeSource
    var selectingDisplayMode by remember { mutableStateOf(false) }

    val actions: @Composable RowScope.() -> Unit = {
        AppBarActions(
            actions = persistentListOf<AppBar.AppBarAction>().builder()
                .apply {
                    add(
                        AppBar.Action(
                            title = stringResource(MR.strings.action_display_mode),
                            icon = if (displayMode == LibraryDisplayMode.List) {
                                Icons.AutoMirrored.Filled.ViewList
                            } else {
                                Icons.Filled.ViewModule
                            },
                            onClick = { selectingDisplayMode = true },
                        ),
                    )
                    if (isLocalSource) {
                        add(AppBar.OverflowAction(title = stringResource(MR.strings.label_help), onClick = onHelpClick))
                    } else {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_open_in_web_view),
                                onClick = onWebViewClick,
                            ),
                        )
                    }
                    if (isConfigurableSource) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_settings),
                                onClick = onSettingsClick,
                            ),
                        )
                    }
                }
                .build(),
        )
        DropdownMenu(
            expanded = selectingDisplayMode,
            onDismissRequest = { selectingDisplayMode = false },
        ) {
            RadioMenuItem(
                text = { Text(stringResource(MR.strings.action_display_comfortable_grid)) },
                isChecked = displayMode == LibraryDisplayMode.ComfortableGrid,
            ) {
                selectingDisplayMode = false
                onDisplayModeChange(LibraryDisplayMode.ComfortableGrid)
            }
            RadioMenuItem(
                text = { Text(stringResource(MR.strings.action_display_grid)) },
                isChecked = displayMode == LibraryDisplayMode.CompactGrid,
            ) {
                selectingDisplayMode = false
                onDisplayModeChange(LibraryDisplayMode.CompactGrid)
            }
            if (newUi) {
                RadioMenuItem(
                    text = { Text(stringResource(MR.strings.action_display_cover_only_grid)) },
                    isChecked = displayMode == LibraryDisplayMode.CoverOnlyGrid,
                ) {
                    selectingDisplayMode = false
                    onDisplayModeChange(LibraryDisplayMode.CoverOnlyGrid)
                }
            }
            RadioMenuItem(
                text = { Text(stringResource(MR.strings.action_display_list)) },
                isChecked = displayMode == LibraryDisplayMode.List,
            ) {
                selectingDisplayMode = false
                onDisplayModeChange(LibraryDisplayMode.List)
            }
        }
    }

    if (newUi) {
        BrowseSourceDesignToolbar(
            title = title,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            navigateUp = navigateUp,
            onSearch = onSearch,
            scrollBehavior = scrollBehavior,
            actions = actions,
        )
    } else {
        SearchToolbar(
            navigateUp = navigateUp,
            titleContent = { AppBarTitle(title) },
            searchQuery = searchQuery,
            onChangeSearchQuery = onSearchQueryChange,
            onSearch = onSearch,
            onClickCloseSearch = navigateUp,
            actions = actions,
            scrollBehavior = scrollBehavior,
        )
    }
}
