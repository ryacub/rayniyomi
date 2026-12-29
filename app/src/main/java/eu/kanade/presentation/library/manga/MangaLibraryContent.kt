package eu.kanade.presentation.library.manga

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.presentation.core.components.material.PullRefresh
import kotlin.time.Duration.Companion.seconds

@Composable
fun MangaLibraryContent(
    categories: List<Category>,
    searchQuery: String?,
    selection: List<LibraryManga>,
    contentPadding: PaddingValues,
    currentPage: () -> Int,
    hasActiveFilters: Boolean,
    showPageTabs: Boolean,
    onChangeCurrentPage: (Int) -> Unit,
    onMangaClicked: (Long) -> Unit,
    onContinueReadingClicked: ((LibraryManga) -> Unit)?,
    onToggleSelection: (LibraryManga) -> Unit,
    onToggleRangeSelection: (LibraryManga) -> Unit,
    onRefresh: (Category?) -> Boolean,
    onGlobalSearchClicked: () -> Unit,
    getNumberOfMangaForCategory: (Category) -> Int?,
    displayMode: LibraryDisplayMode,
    getColumnsForOrientation: (Boolean) -> PreferenceMutableState<Int>,
    libraryListSize: Int,
    newLayout: LibraryNewLayout? = null,
    cardOptions: CardOptions,
    chipRow: (@Composable () -> Unit)? = null,
    getLibraryForPage: (Int) -> List<MangaLibraryItem>,
) {
    Column(
        modifier = Modifier.padding(
            top = contentPadding.calculateTopPadding(),
            start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
            end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
        ),
    ) {
        val coercedCurrentPage = remember { currentPage().coerceIn(0, categories.lastIndex.coerceAtLeast(0)) }
        val pagerState = rememberPagerState(coercedCurrentPage) { categories.size }
        val pageScrollStates = remember { mutableStateMapOf<Int, ScrollableState>() }
        val isPageScrolled by remember(pagerState.currentPage) {
            derivedStateOf { pageScrollStates[pagerState.currentPage]?.canScrollBackward == true }
        }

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
                    getNumberOfItemsForCategory = getNumberOfMangaForCategory,
                ) { scope.launch { pagerState.animateScrollToPage(it) } }
            }
        }

        val notSelectionMode = selection.isEmpty()
        val onClickManga = { manga: LibraryManga ->
            if (notSelectionMode) {
                onMangaClicked(manga.manga.id)
            } else {
                onToggleSelection(manga)
            }
        }

        PullRefresh(
            refreshing = isRefreshing,
            onRefresh = {
                val started = onRefresh(categories.getOrNull(currentPage()))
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
                MangaLibraryPager(
                    state = pagerState,
                    contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                    hasActiveFilters = hasActiveFilters,
                    selectedManga = selection,
                    searchQuery = searchQuery,
                    onGlobalSearchClicked = onGlobalSearchClicked,
                    displayMode = displayMode,
                    getColumnsForOrientation = getColumnsForOrientation,
                    libraryListSize = libraryListSize,
                    onPageScrollState = { page, scrollState ->
                        if (scrollState == null) pageScrollStates.remove(page) else pageScrollStates[page] = scrollState
                    },
                    getLibraryForPage = getLibraryForPage,
                    onClickManga = onClickManga,
                    onLongClickManga = onToggleRangeSelection,
                    onClickContinueReading = onContinueReadingClicked,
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
                        chipRow?.invoke()
                        if (showChips) {
                            LibraryCategoryChips(
                                chips = categories.map {
                                    LibraryCategoryChip(
                                        it.visualName(categoriesById, context),
                                        getNumberOfMangaForCategory(it),
                                    )
                                },
                                selectedIndex = page,
                                onClick = { scope.launch { pagerState.animateScrollToPage(it) } },
                            )
                        }
                        newLayout.hero()
                        newLayout.categoryNameLine(page)
                    },
                    modifier = Modifier.fillMaxSize(),
                    isContentScrolled = isPageScrolled,
                    pinned = { isListScrolled -> newLayout.toolsRow(page, isListScrolled) },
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
