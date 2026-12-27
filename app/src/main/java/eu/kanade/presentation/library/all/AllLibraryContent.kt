package eu.kanade.presentation.library.all

import android.content.res.Configuration
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.LibraryToolsRow
import eu.kanade.presentation.library.components.PillMedia
import eu.kanade.presentation.util.LocalActiveCoverPage
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import eu.kanade.tachiyomi.ui.library.all.ALL_DEFAULT_CATEGORY_KEY
import eu.kanade.tachiyomi.ui.library.all.AllCategory
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.AllLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.all.categoryNameLine
import eu.kanade.tachiyomi.ui.library.all.categoryTabsVisible
import eu.kanade.tachiyomi.ui.library.all.continueProgress
import eu.kanade.tachiyomi.ui.library.all.cover
import eu.kanade.tachiyomi.ui.library.all.layoutButtonShowsList
import eu.kanade.tachiyomi.ui.library.all.showCountPills
import eu.kanade.tachiyomi.ui.library.all.title
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Duration.Companion.seconds

@Composable
fun AllLibraryContent(
    state: AllLibraryScreenModel.State,
    contentPadding: PaddingValues,
    chipRow: (@Composable () -> Unit)?,
    updateStatus: @Composable () -> Unit,
    currentPage: () -> Int,
    onChangeCurrentPage: (Int) -> Unit,
    columnsFor: (isLandscape: Boolean) -> Int,
    onClickItem: (AllLibraryItem) -> Unit,
    onToggleSelection: (AllLibraryItem) -> Unit,
    onToggleRangeSelection: (AllLibraryItem) -> Unit,
    onClickContinueEntry: (AllLibraryItem) -> Unit,
    onClickCoverContinue: (AllLibraryItem) -> Unit,
    onOpenHistory: () -> Unit,
    onRefresh: (AllCategory?) -> Boolean,
    onGlobalSearchClicked: () -> Unit,
    onClickSort: () -> Unit,
    onClickFilter: () -> Unit,
    onClickLayout: () -> Unit,
) {
    val categories = state.categories
    Column(
        modifier = Modifier.padding(
            top = contentPadding.calculateTopPadding(),
            start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
            end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
        ),
    ) {
        updateStatus()

        val pagerState = rememberPagerState(currentPage().coerceAtMost(categories.lastIndex).coerceAtLeast(0)) {
            categories.size
        }
        val scope = rememberCoroutineScope()
        var isRefreshing by remember(pagerState.currentPage) { mutableStateOf(false) }
        val notSelectionMode = !state.selectionMode

        LaunchedEffect(categories) {
            if (categories.isNotEmpty() && categories.size <= pagerState.currentPage) {
                pagerState.scrollToPage(categories.lastIndex)
            }
        }

        val tabsVisible = categoryTabsVisible(state.showCategoryTabs, categories.size, state.searchQuery)
        val showCounts = showCountPills(state.showItemCount, state.searchQuery)
        val defaultName = stringResource(MR.strings.label_default)
        val names = categories.map { if (it.key == ALL_DEFAULT_CATEGORY_KEY) defaultName else it.name }
        val page = pagerState.currentPage.coerceIn(0, categories.lastIndex.coerceAtLeast(0))
        val pageScrollStates = remember { mutableStateMapOf<Int, ScrollableState>() }
        val isPageScrolled by remember(pagerState.currentPage, state.library) {
            derivedStateOf {
                state.itemsForPage(pagerState.currentPage).isNotEmpty() &&
                    pageScrollStates[pagerState.currentPage]?.canScrollBackward == true
            }
        }

        PullRefresh(
            refreshing = isRefreshing,
            onRefresh = {
                val started = onRefresh(categories.getOrNull(currentPage()))
                if (!started) return@PullRefresh
                scope.launch {
                    isRefreshing = true
                    delay(1.seconds)
                    isRefreshing = false
                }
            },
            enabled = notSelectionMode,
        ) {
            CollapsingHeaderColumn(
                header = {
                    chipRow?.invoke()
                    if (tabsVisible) {
                        AllLibraryTabs(
                            tabs = categories.mapIndexed { index, _ ->
                                AllTab(
                                    name = names[index],
                                    count = state.itemsForPage(index).size.takeIf { showCounts },
                                )
                            },
                            selectedIndex = page,
                            onClickTab = { scope.launch { pagerState.animateScrollToPage(it) } },
                        )
                    }
                    val continueItems = state.continueRow
                    if (continueItems.isNotEmpty()) {
                        val models = continueItems.map { it.toContinueModel() }
                        ContinueRow(
                            items = models,
                            onOpen = { model -> continueItems.firstOrNull { it.key == model.key }?.let(onClickItem) },
                            onResume = { model ->
                                continueItems.firstOrNull { it.key == model.key }?.let(onClickContinueEntry)
                            },
                            onOpenHistory = onOpenHistory,
                        )
                    }
                    categoryNameLine(
                        selectorVisible = tabsVisible,
                        categoryCount = categories.size,
                        name = names.getOrNull(page).orEmpty(),
                        itemCount = state.itemsForPage(page).size,
                        showCount = showCounts,
                    )?.let { name ->
                        Text(
                            text = name,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                modifier = Modifier.fillMaxSize(),
                isContentScrolled = isPageScrolled,
                pinned = { isListScrolled ->
                    LibraryToolsRow(
                        sortLabel = stringResource(state.sort.type.shortLabelRes),
                        activeFilterCount = state.activeFilterCount,
                        showsListIcon = layoutButtonShowsList(state.displayMode),
                        isListScrolled = isListScrolled,
                        onClickSort = onClickSort,
                        onClickFilter = onClickFilter,
                        onClickLayout = onClickLayout,
                    )
                },
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val density = LocalDensity.current
                    val containerHeightPx = with(density) { this@BoxWithConstraints.maxHeight.roundToPx() }
                    val configuration = LocalConfiguration.current
                    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                    val columns = columnsFor(isLandscape)
                    val selectedKeys = remember(state.selection) { state.selection.mapTo(HashSet()) { it.key } }

                    HorizontalPager(
                        modifier = Modifier.fillMaxSize(),
                        state = pagerState,
                        verticalAlignment = Alignment.Top,
                    ) { pageIndex ->
                        if (pageIndex !in ((pagerState.currentPage - 1)..(pagerState.currentPage + 1))) {
                            return@HorizontalPager
                        }
                        val listState = rememberLazyListState()
                        val gridState = rememberLazyGridState()
                        val pageScrollState: ScrollableState = if (state.displayMode == LibraryDisplayMode.List) {
                            listState
                        } else {
                            gridState
                        }
                        DisposableEffect(pageIndex, pageScrollState) {
                            pageScrollStates[pageIndex] = pageScrollState
                            onDispose { pageScrollStates.remove(pageIndex) }
                        }
                        CompositionLocalProvider(LocalActiveCoverPage provides (pageIndex == pagerState.settledPage)) {
                            AllLibraryPage(
                                items = state.itemsForPage(pageIndex),
                                mode = state.displayMode,
                                columnsPref = columns,
                                listRows = state.listRows,
                                containerHeight = containerHeightPx,
                                options = state.cardOptions,
                                selectedKeys = selectedKeys,
                                searchQuery = state.searchQuery,
                                hasActiveFilters = state.hasActiveFilters || state.activeFilterCount > 0,
                                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                                onClick = { item ->
                                    if (notSelectionMode) onClickItem(item) else onToggleSelection(item)
                                },
                                onLongClick = onToggleRangeSelection,
                                onClickContinue = onClickCoverContinue.takeIf { state.showContinueButton },
                                onGlobalSearchClicked = onGlobalSearchClicked,
                                listState = listState,
                                gridState = gridState,
                            )
                        }
                    }
                }
            }
        }

        LaunchedEffect(pagerState.currentPage) {
            onChangeCurrentPage(pagerState.currentPage)
        }
    }
}

private fun AllLibraryItem.toContinueModel(): ContinueCardModel {
    val progress = continueProgress()
    return ContinueCardModel(
        key = key,
        coverData = cover,
        title = title,
        media = if (media == LibraryMedia.MANGA) PillMedia.MANGA else PillMedia.ANIME,
        seen = progress.seen,
        fraction = progress.fraction,
    )
}
