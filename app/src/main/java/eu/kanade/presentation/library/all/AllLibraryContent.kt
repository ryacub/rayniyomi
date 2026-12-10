package eu.kanade.presentation.library.all

import android.content.res.Configuration
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import eu.kanade.presentation.library.components.PillMedia
import eu.kanade.presentation.util.LocalActiveCoverPage
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import eu.kanade.tachiyomi.ui.library.all.ALL_DEFAULT_CATEGORY_KEY
import eu.kanade.tachiyomi.ui.library.all.AllCategory
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.AllLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.all.catalogHeader
import eu.kanade.tachiyomi.ui.library.all.categoryTabsVisible
import eu.kanade.tachiyomi.ui.library.all.continueProgress
import eu.kanade.tachiyomi.ui.library.all.cover
import eu.kanade.tachiyomi.ui.library.all.layoutButtonShowsList
import eu.kanade.tachiyomi.ui.library.all.showCountPills
import eu.kanade.tachiyomi.ui.library.all.title
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
        chipRow?.invoke()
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
                    val header = catalogHeader(
                        tabsVisible = tabsVisible,
                        showCount = showCounts,
                        libraryCount = state.libraryCount,
                        categoryName = names.getOrNull(page).orEmpty(),
                        categoryCount = state.itemsForPage(page).size,
                    )
                    CatalogHeader(
                        title = header.categoryName.takeIf { categories.size > 1 },
                        count = header.count,
                        sortLabel = stringResource(
                            AYMR.strings.all_sort_prefix,
                            stringResource(state.sort.type.shortLabelRes),
                        ),
                        showsListIcon = layoutButtonShowsList(state.displayMode),
                        onClickSort = onClickSort,
                        onClickLayout = onClickLayout,
                    )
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
                },
                modifier = Modifier.fillMaxSize(),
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
                                hasActiveFilters = state.hasActiveFilters,
                                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                                onClick = { item ->
                                    if (notSelectionMode) onClickItem(item) else onToggleSelection(item)
                                },
                                onLongClick = onToggleRangeSelection,
                                onClickContinue = onClickCoverContinue.takeIf { state.showContinueButton },
                                onGlobalSearchClicked = onGlobalSearchClicked,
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
