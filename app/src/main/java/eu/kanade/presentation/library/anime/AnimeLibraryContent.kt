package eu.kanade.presentation.library.anime

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import eu.kanade.core.preference.PreferenceMutableState
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.library.all.CollapsingHeaderColumn
import eu.kanade.presentation.library.components.LibraryCategoryChip
import eu.kanade.presentation.library.components.LibraryCategoryChips
import eu.kanade.presentation.library.components.LibraryNewLayout
import eu.kanade.presentation.library.components.LibraryTabs
import eu.kanade.tachiyomi.ui.library.all.CardOptions
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.presentation.core.components.material.PullRefresh
import kotlin.time.Duration.Companion.seconds

@Composable
fun AnimeLibraryContent(
    categories: List<Category>,
    searchQuery: String?,
    selection: List<LibraryAnime>,
    contentPadding: PaddingValues,
    currentPage: () -> Int,
    hasActiveFilters: Boolean,
    showPageTabs: Boolean,
    onChangeCurrentPage: (Int) -> Unit,
    onAnimeClicked: (Long) -> Unit,
    onContinueWatchingClicked: ((LibraryAnime) -> Unit)?,
    onToggleSelection: (LibraryAnime) -> Unit,
    onToggleRangeSelection: (LibraryAnime) -> Unit,
    onRefresh: (Category?) -> Boolean,
    onGlobalSearchClicked: () -> Unit,
    getNumberOfAnimeForCategory: (Category) -> Int?,
    displayMode: LibraryDisplayMode,
    getColumnsForOrientation: (Boolean) -> PreferenceMutableState<Int>,
    libraryListSize: Int,
    newLayout: LibraryNewLayout? = null,
    cardOptions: CardOptions,
    getAnimeLibraryForPage: (Int) -> List<AnimeLibraryItem>,
) {
    Column(
        modifier = Modifier.padding(
            top = contentPadding.calculateTopPadding(),
            start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
            end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
        ),
    ) {
        val coercedCurrentPage = remember { currentPage().coerceAtMost(categories.lastIndex) }
        val pagerState = rememberPagerState(coercedCurrentPage) { categories.size }

        val scope = rememberCoroutineScope()
        var isRefreshing by remember(pagerState.currentPage) { mutableStateOf(false) }

        val showChips = showPageTabs && categories.size > 1
        if (showChips) {
            LaunchedEffect(categories) {
                if (categories.size <= pagerState.currentPage) {
                    pagerState.scrollToPage(categories.size - 1)
                }
            }
            if (newLayout == null) {
                LibraryTabs(
                    categories = categories,
                    pagerState = pagerState,
                    getNumberOfItemsForCategory = getNumberOfAnimeForCategory,
                ) { scope.launch { pagerState.animateScrollToPage(it) } }
            }
        }

        val notSelectionMode = selection.isEmpty()
        val onClickAnime = { anime: LibraryAnime ->
            if (notSelectionMode) {
                onAnimeClicked(anime.anime.id)
            } else {
                onToggleSelection(anime)
            }
        }

        PullRefresh(
            refreshing = isRefreshing,
            onRefresh = {
                val started = onRefresh(categories[currentPage()])
                if (!started) return@PullRefresh
                scope.launch {
                    // Fake refresh status but hide it after a second as it's a long running task
                    isRefreshing = true
                    delay(1.seconds)
                    isRefreshing = false
                }
            },
            enabled = notSelectionMode,
        ) {
            val pager: @Composable () -> Unit = {
                AnimeLibraryPager(
                    state = pagerState,
                    contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                    hasActiveFilters = hasActiveFilters,
                    selectedAnime = selection,
                    searchQuery = searchQuery,
                    onGlobalSearchClicked = onGlobalSearchClicked,
                    displayMode = displayMode,
                    getColumnsForOrientation = getColumnsForOrientation,
                    libraryListSize = libraryListSize,
                    getLibraryForPage = getAnimeLibraryForPage,
                    onClickAnime = onClickAnime,
                    onLongClickAnime = onToggleRangeSelection,
                    onClickContinueWatching = onContinueWatchingClicked,
                    cardOptions = cardOptions,
                )
            }
            if (newLayout == null) {
                pager()
            } else {
                val context = LocalContext.current
                val categoriesById = remember(categories) { categories.associateBy { it.id } }
                val page = pagerState.currentPage.coerceIn(0, categories.lastIndex.coerceAtLeast(0))
                CollapsingHeaderColumn(
                    header = {
                        if (showChips) {
                            LibraryCategoryChips(
                                chips = categories.map {
                                    LibraryCategoryChip(
                                        it.visualName(categoriesById, context),
                                        getNumberOfAnimeForCategory(it),
                                    )
                                },
                                selectedIndex = page,
                                onClick = { scope.launch { pagerState.animateScrollToPage(it) } },
                            )
                        }
                        newLayout.hero()
                        newLayout.collectionHeader(page)
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    pager()
                }
            }
        }

        LaunchedEffect(pagerState.currentPage) {
            onChangeCurrentPage(pagerState.currentPage)
        }
    }
}
