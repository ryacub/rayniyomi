package eu.kanade.presentation.entries.manga

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastMap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.entries.manga.model.downloadedFilter
import eu.kanade.presentation.components.relativeDateTimeText
import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.presentation.entries.EntryScreenItem
import eu.kanade.presentation.entries.components.CoverHandoffState
import eu.kanade.presentation.entries.components.EntryBottomActionMenu
import eu.kanade.presentation.entries.components.EntryToolbar
import eu.kanade.presentation.entries.components.EntryToolsRow
import eu.kanade.presentation.entries.components.ItemHeader
import eu.kanade.presentation.entries.components.LocalCoverHandoff
import eu.kanade.presentation.entries.components.MissingItemCountListItem
import eu.kanade.presentation.entries.components.ToolsRowFocusScroll
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.presentation.entries.components.chapterSortKind
import eu.kanade.presentation.entries.components.entrySortShortName
import eu.kanade.presentation.entries.components.entryToolbarColor
import eu.kanade.presentation.entries.components.paneSoftEdge
import eu.kanade.presentation.entries.components.rememberEntryToolsRowState
import eu.kanade.presentation.entries.manga.components.ChapterDownloadAction
import eu.kanade.presentation.entries.manga.components.ChapterTranslationAction
import eu.kanade.presentation.entries.manga.components.ExpandableMangaDescription
import eu.kanade.presentation.entries.manga.components.MangaActionRow
import eu.kanade.presentation.entries.manga.components.MangaChapterListItem
import eu.kanade.presentation.entries.manga.components.MangaInfoBox
import eu.kanade.presentation.entries.manga.components.MangaTranslationSummaryCard
import eu.kanade.presentation.theme.cover.EntryDynamicCoverTheme
import eu.kanade.presentation.theme.cover.mangaCoverThemeKey
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.manga.getNameForMangaInfo
import eu.kanade.tachiyomi.ui.browse.manga.extension.details.MangaSourcePreferencesScreen
import eu.kanade.tachiyomi.ui.entries.manga.ChapterList
import eu.kanade.tachiyomi.ui.entries.manga.MangaChapterVersion
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreenModel
import eu.kanade.tachiyomi.ui.reader.CoverHandoff
import eu.kanade.tachiyomi.util.chapter.resumeChapter
import eu.kanade.tachiyomi.util.system.copyToClipboard
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.service.missingChaptersCount
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.model.StubMangaSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Scroller
import tachiyomi.presentation.core.components.TwoPanelBox
import tachiyomi.presentation.core.components.VerticalFastScroller
import tachiyomi.presentation.core.components.material.ExtendedFloatingActionButton
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle
import tachiyomi.presentation.core.util.shouldExpandFAB
import tachiyomi.source.local.entries.manga.isLocal
import java.time.Instant

@Composable
fun MangaScreen(
    state: MangaScreenModel.State.Success,
    snackbarHostState: SnackbarHostState,
    nextUpdate: Instant?,
    isTabletUi: Boolean,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: (Chapter, CoverHandoff?) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,

    // For tags menu
    onTagSearch: (String) -> Unit,

    onFilterButtonClicked: () -> Unit,
    onSortButtonClicked: () -> Unit,
    onDisplayOptionsClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueReading: (() -> CoverHandoff?) -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditFetchIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,

    // For bottom action menu
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onMultiDeleteClicked: (List<Chapter>) -> Unit,

    // For chapter swipe
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,

    // For translation
    onTranslationChapter: ((ChapterList.Item, ChapterTranslationAction) -> Unit)?,

    // Chapter selection
    onChapterSelected: (ChapterList.Item, Boolean, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
    onLinkSources: (() -> Unit)? = null,
    onUnlinkSources: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val coverHandoffState = remember { CoverHandoffState() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { coverHandoffState.reveal() }
    val view = LocalView.current
    val coverHandoff: () -> CoverHandoff? = {
        coverHandoffState.take(view.width, view.height, state.manga.thumbnailUrl)
    }
    var selectedVersions by remember { mutableStateOf<List<MangaChapterVersion>?>(null) }
    val handleChapterClick: (Chapter) -> Unit = { chapter ->
        val item = state.processedChapters.firstOrNull { it.chapter.id == chapter.id }
        if (item != null && item.versions.size > 1) {
            selectedVersions = item.versions
        } else {
            onChapterClicked(chapter, coverHandoff())
        }
    }
    val onCopyTagToClipboard: (tag: String) -> Unit = {
        if (it.isNotEmpty()) {
            context.copyToClipboard(it, it)
        }
    }

    val navigator = LocalNavigator.currentOrThrow
    val onSettingsClicked: (() -> Unit)? = {
        navigator.push(MangaSourcePreferencesScreen(state.source.id))
    }.takeIf { state.source is ConfigurableSource }
    val uiPreferences = remember { appGraph.uiPreferences }
    val dynamicCoverThemeEnabled by uiPreferences.dynamicEntryCoverTheming().collectAsStateWithLifecycle()
    val newUi by uiPreferences.newUi().collectAsStateWithLifecycle()
    val amoledTheme by uiPreferences.themeDarkAmoled().collectAsStateWithLifecycle()
    val coverThemeCacheKey = remember(state.manga) {
        mangaCoverThemeKey(state.manga)
    }

    CompositionLocalProvider(LocalCoverHandoff provides coverHandoffState) {
        EntryDynamicCoverTheme(
            enabled = dynamicCoverThemeEnabled,
            coverData = state.manga,
            cacheKey = coverThemeCacheKey,
            strongestHue = newUi,
            amoled = amoledTheme,
        ) {
            if (!isTabletUi) {
                MangaScreenSmallImpl(
                    state = state,
                    snackbarHostState = snackbarHostState,
                    newUi = newUi,
                    nextUpdate = nextUpdate,
                    chapterSwipeStartAction = chapterSwipeStartAction,
                    chapterSwipeEndAction = chapterSwipeEndAction,
                    navigateUp = navigateUp,
                    onChapterClicked = handleChapterClick,
                    onDownloadChapter = onDownloadChapter,
                    onAddToLibraryClicked = onAddToLibraryClicked,
                    onWebViewClicked = onWebViewClicked,
                    onWebViewLongClicked = onWebViewLongClicked,
                    onTrackingClicked = onTrackingClicked,
                    onTagSearch = onTagSearch,
                    onCopyTagToClipboard = onCopyTagToClipboard,
                    onFilterClicked = onFilterButtonClicked,
                    onSortButtonClicked = onSortButtonClicked,
                    onDisplayOptionsClicked = onDisplayOptionsClicked,
                    onRefresh = onRefresh,
                    onContinueReading = { onContinueReading(coverHandoff) },
                    onSearch = onSearch,
                    onCoverClicked = onCoverClicked,
                    onShareClicked = onShareClicked,
                    onDownloadActionClicked = onDownloadActionClicked,
                    onEditCategoryClicked = onEditCategoryClicked,
                    onEditIntervalClicked = onEditFetchIntervalClicked,
                    onMigrateClicked = onMigrateClicked,
                    onMultiBookmarkClicked = onMultiBookmarkClicked,
                    onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                    onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
                    onMultiDeleteClicked = onMultiDeleteClicked,
                    onChapterSwipe = onChapterSwipe,
                    onTranslationChapter = onTranslationChapter,
                    onChapterSelected = onChapterSelected,
                    onAllChapterSelected = onAllChapterSelected,
                    onInvertSelection = onInvertSelection,
                    onLinkSources = onLinkSources,
                    onUnlinkSources = onUnlinkSources,
                    onSettingsClicked = onSettingsClicked,
                )
            } else {
                MangaScreenLargeImpl(
                    state = state,
                    snackbarHostState = snackbarHostState,
                    newUi = newUi,
                    chapterSwipeStartAction = chapterSwipeStartAction,
                    chapterSwipeEndAction = chapterSwipeEndAction,
                    nextUpdate = nextUpdate,
                    navigateUp = navigateUp,
                    onChapterClicked = handleChapterClick,
                    onDownloadChapter = onDownloadChapter,
                    onAddToLibraryClicked = onAddToLibraryClicked,
                    onWebViewClicked = onWebViewClicked,
                    onWebViewLongClicked = onWebViewLongClicked,
                    onTrackingClicked = onTrackingClicked,
                    onTagSearch = onTagSearch,
                    onCopyTagToClipboard = onCopyTagToClipboard,
                    onFilterButtonClicked = onFilterButtonClicked,
                    onSortButtonClicked = onSortButtonClicked,
                    onDisplayOptionsClicked = onDisplayOptionsClicked,
                    onRefresh = onRefresh,
                    onContinueReading = { onContinueReading(coverHandoff) },
                    onSearch = onSearch,
                    onCoverClicked = onCoverClicked,
                    onShareClicked = onShareClicked,
                    onDownloadActionClicked = onDownloadActionClicked,
                    onEditCategoryClicked = onEditCategoryClicked,
                    onEditIntervalClicked = onEditFetchIntervalClicked,
                    onMigrateClicked = onMigrateClicked,
                    onMultiBookmarkClicked = onMultiBookmarkClicked,
                    onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                    onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
                    onMultiDeleteClicked = onMultiDeleteClicked,
                    onChapterSwipe = onChapterSwipe,
                    onTranslationChapter = onTranslationChapter,
                    onChapterSelected = onChapterSelected,
                    onAllChapterSelected = onAllChapterSelected,
                    onInvertSelection = onInvertSelection,
                    onLinkSources = onLinkSources,
                    onUnlinkSources = onUnlinkSources,
                    onSettingsClicked = onSettingsClicked,
                )
            }
        }
    }

    selectedVersions?.let { versions ->
        LinkedMangaVersionDialog(
            versions = versions,
            onDismissRequest = { selectedVersions = null },
            onVersionSelected = { version ->
                selectedVersions = null
                onChapterClicked(version.chapter, coverHandoff())
            },
        )
    }
}

@Composable
private fun MangaScreenSmallImpl(
    state: MangaScreenModel.State.Success,
    snackbarHostState: SnackbarHostState,
    newUi: Boolean,
    nextUpdate: Instant?,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,

    onFilterClicked: () -> Unit,
    onSortButtonClicked: () -> Unit,
    onDisplayOptionsClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueReading: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onSettingsClicked: (() -> Unit)?,

    // For bottom action menu
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onMultiDeleteClicked: (List<Chapter>) -> Unit,

    // For chapter swipe
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,

    // For translation
    onTranslationChapter: ((ChapterList.Item, ChapterTranslationAction) -> Unit)?,

    // Chapter selection
    onChapterSelected: (ChapterList.Item, Boolean, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
    onLinkSources: (() -> Unit)?,
    onUnlinkSources: (() -> Unit)?,
) {
    val chapterListState = rememberLazyListState()
    val toolsRowState = rememberEntryToolsRowState()

    val resumeChapter = remember(state.chapters, state.manga) { state.chapters.resumeChapter(state.manga) }
    val (chapters, listItem, isAnySelected) = remember(state) {
        Triple(
            first = state.processedChapters,
            second = state.chapterListItems,
            third = state.isAnySelected,
        )
    }

    BackHandler(onBack = {
        if (isAnySelected) {
            onAllChapterSelected(false)
        } else {
            navigateUp()
        }
    })

    Scaffold(
        topBar = {
            val selectedChapterCount: Int = remember(chapters) {
                chapters.count { it.selected }
            }
            val isFirstItemVisible by remember {
                derivedStateOf { chapterListState.firstVisibleItemIndex == 0 }
            }
            val isFirstItemScrolled by remember {
                derivedStateOf { chapterListState.firstVisibleItemScrollOffset > 0 }
            }
            val titleAlpha by animateFloatAsState(
                if (!isFirstItemVisible) 1f else 0f,
                label = "Top Bar Title",
            )
            val backgroundAlpha by animateFloatAsState(
                if (!isFirstItemVisible || isFirstItemScrolled) 1f else 0f,
                label = "Top Bar Background",
            )
            EntryToolbar(
                title = state.manga.title,
                hasFilters = state.filterActive,
                navigateUp = navigateUp,
                onClickFilter = if (newUi) null else onFilterClicked,
                onClickDisplayOptions = if (newUi) onDisplayOptionsClicked else null,
                onClickShare = onShareClicked,
                onClickDownload = onDownloadActionClicked,
                onClickEditCategory = onEditCategoryClicked,
                onClickRefresh = onRefresh,
                onClickMigrate = onMigrateClicked,
                onClickSettings = onSettingsClicked,
                changeAnimeSkipIntro = null,
                actionModeCounter = selectedChapterCount,
                onCancelActionMode = { onAllChapterSelected(false) },
                onSelectAll = { onAllChapterSelected(true) },
                onInvertSelection = { onInvertSelection() },
                titleAlphaProvider = { titleAlpha },
                backgroundAlphaProvider = { backgroundAlpha },
                isManga = true,
                onClickLinkSources = onLinkSources,
                onClickUnlinkSources = onUnlinkSources,
                softEdge = newUi,
                softEdgeLimit = { toolsRowState.rowTop.toFloat() },
            )
        },
        bottomBar = {
            val selectedChapters = remember(chapters) {
                chapters.filter { it.selected }
            }
            SharedMangaBottomActionMenu(
                selected = selectedChapters,
                onMultiBookmarkClicked = onMultiBookmarkClicked,
                onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
                onDownloadChapter = onDownloadChapter,
                onMultiDeleteClicked = onMultiDeleteClicked,
                fillFraction = 1f,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            val isFABVisible = remember(state, isAnySelected) { state.showsContinue(isAnySelected) }
            AnimatedVisibility(
                visible = isFABVisible,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                ExtendedFloatingActionButton(
                    text = {
                        ResumeChapterFabText(resumeChapter, isLinked = state.mangaSourceLink != null)
                    },
                    icon = { Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null) },
                    onClick = onContinueReading,
                    expanded = chapterListState.shouldExpandFAB(),
                )
            }
        },
    ) { contentPadding ->
        val topPadding = contentPadding.calculateTopPadding()
        val toolsRowHeight = with(LocalDensity.current) { toolsRowState.rowHeight.toDp() }

        PullRefresh(
            refreshing = state.isRefreshingData,
            onRefresh = onRefresh,
            enabled = !isAnySelected,
            indicatorPadding = PaddingValues(top = topPadding),
        ) {
            val layoutDirection = LocalLayoutDirection.current
            ToolsRowFocusScroll(
                enabled = newUi,
                toolbarBottom = topPadding,
                state = toolsRowState,
            ) { outerSpec ->
                VerticalFastScroller(
                    listState = chapterListState,
                    topContentPadding = if (newUi) topPadding + toolsRowHeight else topPadding,
                    endContentPadding = contentPadding.calculateEndPadding(layoutDirection),
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxHeight(),
                        state = chapterListState,
                        contentPadding = PaddingValues(
                            start = contentPadding.calculateStartPadding(layoutDirection),
                            end = contentPadding.calculateEndPadding(layoutDirection),
                            bottom = contentPadding.calculateBottomPadding(),
                        ),
                    ) {
                        item(
                            key = EntryScreenItem.INFO_BOX,
                            contentType = EntryScreenItem.INFO_BOX,
                        ) {
                            MangaInfoBox(
                                isTabletUi = false,
                                appBarPadding = topPadding,
                                manga = state.manga,
                                sourceName = remember { state.source.getNameForMangaInfo() },
                                isStubSource = remember { state.source is StubMangaSource },
                                onCoverClick = onCoverClicked,
                                doSearch = onSearch,
                            )
                        }

                        item(
                            key = EntryScreenItem.ACTION_ROW,
                            contentType = EntryScreenItem.ACTION_ROW,
                        ) {
                            MangaActionRow(
                                favorite = state.manga.favorite,
                                libraryConfirmations = state.libraryConfirmations,
                                trackingCount = state.trackingCount,
                                nextUpdate = nextUpdate,
                                isUserIntervalMode = state.manga.fetchInterval < 0,
                                onAddToLibraryClicked = onAddToLibraryClicked,
                                onWebViewClicked = onWebViewClicked,
                                onWebViewLongClicked = onWebViewLongClicked,
                                onTrackingClicked = onTrackingClicked,
                                onEditIntervalClicked = onEditIntervalClicked,
                                onEditCategory = onEditCategoryClicked,
                            )
                        }

                        item(
                            key = EntryScreenItem.DESCRIPTION_WITH_TAG,
                            contentType = EntryScreenItem.DESCRIPTION_WITH_TAG,
                        ) {
                            CompositionLocalProvider(LocalBringIntoViewSpec provides outerSpec) {
                                ExpandableMangaDescription(
                                    defaultExpandState = state.isFromSource,
                                    description = state.manga.description,
                                    tagsProvider = { state.manga.genre },
                                    onTagSearch = onTagSearch,
                                    onCopyTagToClipboard = onCopyTagToClipboard,
                                )
                            }
                        }

                        if (onLinkSources != null || state.mangaSourceLink != null) {
                            item(key = "manga-sources-status") {
                                MangaSourcesStatus(
                                    state = state,
                                    onFindAnotherSource = onLinkSources,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                        item(
                            key = EntryScreenItem.ITEM_HEADER,
                            contentType = EntryScreenItem.ITEM_HEADER,
                        ) {
                            val missingChaptersCount = remember(chapters) {
                                chapters.map { it.chapter.chapterNumber }.missingChaptersCount()
                            }
                            ItemHeader(
                                enabled = !isAnySelected,
                                itemCount = chapters.size,
                                missingItemsCount = missingChaptersCount,
                                onClick = if (newUi) null else onFilterClicked,
                                isManga = true,
                                onRefreshOutdatedList = onRefresh.takeIf { state.isListOutdated },
                            )
                        }

                        if (newUi) {
                            stickyHeader(key = "${Scroller.STICKY_HEADER_KEY_PREFIX}tools-row") {
                                EntryToolsRow(
                                    sortName = stringResource(entrySortShortName(chapterSortKind(state.manga.sorting))),
                                    activeFilterCount = activeFilterCount(
                                        listOf(
                                            state.manga.downloadedFilter,
                                            state.manga.unreadFilter,
                                            state.manga.bookmarkedFilter,
                                        ),
                                        scanlatorActive = state.scanlatorFilterActive,
                                        rangeActive = state.chapterRange != null,
                                    ),
                                    enabled = !isAnySelected,
                                    hasItems = chapters.isNotEmpty(),
                                    toolbarBottom = topPadding,
                                    state = toolsRowState,
                                    onClickSort = onSortButtonClicked,
                                    onClickFilter = onFilterClicked,
                                )
                            }
                        }

                        item(
                            key = EntryScreenItem.TRANSLATION_SUMMARY,
                            contentType = EntryScreenItem.TRANSLATION_SUMMARY,
                        ) {
                            state.translationSummary?.let { summary ->
                                val expanded = rememberSaveable { mutableStateOf(false) }
                                MangaTranslationSummaryCard(
                                    summary = summary,
                                    expanded = expanded.value,
                                    onToggleExpanded = { expanded.value = !expanded.value },
                                )
                            }
                        }

                        sharedChapterItems(
                            manga = state.manga,
                            chapters = listItem,
                            resumeChapterId = resumeChapter?.id,
                            isAnyChapterSelected = chapters.fastAny { it.selected },
                            chapterSwipeStartAction = chapterSwipeStartAction,
                            chapterSwipeEndAction = chapterSwipeEndAction,
                            onChapterClicked = onChapterClicked,
                            onDownloadChapter = onDownloadChapter,
                            onChapterSelected = onChapterSelected,
                            onChapterSwipe = onChapterSwipe,
                            onTranslationChapter = onTranslationChapter,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MangaScreenLargeImpl(
    state: MangaScreenModel.State.Success,
    snackbarHostState: SnackbarHostState,
    newUi: Boolean,
    nextUpdate: Instant?,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,

    onFilterButtonClicked: () -> Unit,
    onSortButtonClicked: () -> Unit,
    onDisplayOptionsClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueReading: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onSettingsClicked: (() -> Unit)?,

    // For bottom action menu
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onMultiDeleteClicked: (List<Chapter>) -> Unit,

    // For swipe actions
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,

    // For translation
    onTranslationChapter: ((ChapterList.Item, ChapterTranslationAction) -> Unit)?,

    // Chapter selection
    onChapterSelected: (ChapterList.Item, Boolean, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
    onLinkSources: (() -> Unit)?,
    onUnlinkSources: (() -> Unit)?,
) {
    val toolbarColor = entryToolbarColor()
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current

    val resumeChapter = remember(state.chapters, state.manga) { state.chapters.resumeChapter(state.manga) }
    val (chapters, listItem, isAnySelected) = remember(state) {
        Triple(
            first = state.processedChapters,
            second = state.chapterListItems,
            third = state.isAnySelected,
        )
    }

    val insetPadding = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues()
    var topBarHeight by remember { mutableIntStateOf(0) }

    val chapterListState = rememberLazyListState()
    val toolsRowState = rememberEntryToolsRowState()

    BackHandler(onBack = {
        if (isAnySelected) {
            onAllChapterSelected(false)
        } else {
            navigateUp()
        }
    })

    Scaffold(
        topBar = {
            val selectedChapterCount = remember(chapters) {
                chapters.count { it.selected }
            }
            EntryToolbar(
                modifier = Modifier.onSizeChanged { topBarHeight = it.height },
                title = state.manga.title,
                hasFilters = state.filterActive,
                navigateUp = navigateUp,
                onClickFilter = if (newUi) null else onFilterButtonClicked,
                onClickDisplayOptions = if (newUi) onDisplayOptionsClicked else null,
                onClickShare = onShareClicked,
                onClickDownload = onDownloadActionClicked,
                onClickEditCategory = onEditCategoryClicked,
                onClickRefresh = onRefresh,
                onClickMigrate = onMigrateClicked,
                onCancelActionMode = { onAllChapterSelected(false) },
                onClickSettings = onSettingsClicked,
                changeAnimeSkipIntro = null,
                actionModeCounter = selectedChapterCount,
                onSelectAll = { onAllChapterSelected(true) },
                onInvertSelection = { onInvertSelection() },
                titleAlphaProvider = { 1f },
                backgroundAlphaProvider = { 1f },
                isManga = true,
                onClickLinkSources = onLinkSources,
                onClickUnlinkSources = onUnlinkSources,
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.BottomEnd,
            ) {
                val selectedChapters = remember(chapters) {
                    chapters.filter { it.selected }
                }
                SharedMangaBottomActionMenu(
                    selected = selectedChapters,
                    onMultiBookmarkClicked = onMultiBookmarkClicked,
                    onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                    onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
                    onDownloadChapter = onDownloadChapter,
                    onMultiDeleteClicked = onMultiDeleteClicked,
                    fillFraction = 0.5f,
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            val isFABVisible = remember(state, isAnySelected) { state.showsContinue(isAnySelected) }
            AnimatedVisibility(
                visible = isFABVisible,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                ExtendedFloatingActionButton(
                    text = {
                        ResumeChapterFabText(resumeChapter, isLinked = state.mangaSourceLink != null)
                    },
                    icon = { Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null) },
                    onClick = onContinueReading,
                    expanded = chapterListState.shouldExpandFAB(),
                )
            }
        },
    ) { contentPadding ->
        val topPadding = contentPadding.calculateTopPadding()
        val toolsRowHeight = with(density) { toolsRowState.rowHeight.toDp() }
        PullRefresh(
            refreshing = state.isRefreshingData,
            onRefresh = onRefresh,
            enabled = !isAnySelected,
            indicatorPadding = PaddingValues(
                start = insetPadding.calculateStartPadding(layoutDirection),
                top = with(density) { topBarHeight.toDp() },
                end = insetPadding.calculateEndPadding(layoutDirection),
            ),
        ) {
            TwoPanelBox(
                modifier = Modifier.padding(
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    end = contentPadding.calculateEndPadding(layoutDirection),
                ),
                startContent = {
                    val infoPaneScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .paneSoftEdge(
                                newUi,
                                toolbarColor,
                                contentPadding.calculateTopPadding(),
                                infoPaneScrollState,
                            )
                            .verticalScroll(infoPaneScrollState)
                            .padding(bottom = contentPadding.calculateBottomPadding()),
                    ) {
                        MangaInfoBox(
                            isTabletUi = true,
                            appBarPadding = contentPadding.calculateTopPadding(),
                            manga = state.manga,
                            sourceName = remember { state.source.getNameForMangaInfo() },
                            isStubSource = remember { state.source is StubMangaSource },
                            onCoverClick = onCoverClicked,
                            doSearch = onSearch,
                        )
                        MangaActionRow(
                            favorite = state.manga.favorite,
                            libraryConfirmations = state.libraryConfirmations,
                            trackingCount = state.trackingCount,
                            nextUpdate = nextUpdate,
                            isUserIntervalMode = state.manga.fetchInterval < 0,
                            onAddToLibraryClicked = onAddToLibraryClicked,
                            onWebViewClicked = onWebViewClicked,
                            onWebViewLongClicked = onWebViewLongClicked,
                            onTrackingClicked = onTrackingClicked,
                            onEditIntervalClicked = onEditIntervalClicked,
                            onEditCategory = onEditCategoryClicked,
                        )
                        ExpandableMangaDescription(
                            defaultExpandState = true,
                            description = state.manga.description,
                            tagsProvider = { state.manga.genre },
                            onTagSearch = onTagSearch,
                            onCopyTagToClipboard = onCopyTagToClipboard,
                        )
                    }
                },
                endContent = {
                    ToolsRowFocusScroll(
                        enabled = newUi,
                        toolbarBottom = topPadding,
                        state = toolsRowState,
                    ) {
                        VerticalFastScroller(
                            modifier = Modifier.paneSoftEdge(
                                newUi,
                                toolbarColor,
                                topPadding,
                                chapterListState,
                                limit = { toolsRowState.rowTop.toFloat() },
                            ),
                            listState = chapterListState,
                            topContentPadding = if (newUi) topPadding + toolsRowHeight else topPadding,
                        ) {
                            LazyColumn(
                                modifier = Modifier.fillMaxHeight(),
                                state = chapterListState,
                                contentPadding = PaddingValues(
                                    top = contentPadding.calculateTopPadding(),
                                    bottom = contentPadding.calculateBottomPadding(),
                                ),
                            ) {
                                if (onLinkSources != null || state.mangaSourceLink != null) {
                                    item(key = "manga-sources-status") {
                                        MangaSourcesStatus(
                                            state = state,
                                            onFindAnotherSource = onLinkSources,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                                item(
                                    key = EntryScreenItem.ITEM_HEADER,
                                    contentType = EntryScreenItem.ITEM_HEADER,
                                ) {
                                    val missingChaptersCount = remember(chapters) {
                                        chapters.map { it.chapter.chapterNumber }.missingChaptersCount()
                                    }
                                    ItemHeader(
                                        enabled = !isAnySelected,
                                        itemCount = chapters.size,
                                        missingItemsCount = missingChaptersCount,
                                        onClick = if (newUi) null else onFilterButtonClicked,
                                        isManga = true,
                                        onRefreshOutdatedList = onRefresh.takeIf { state.isListOutdated },
                                    )
                                }

                                if (newUi) {
                                    stickyHeader(key = "${Scroller.STICKY_HEADER_KEY_PREFIX}tools-row") {
                                        EntryToolsRow(
                                            sortName = stringResource(
                                                entrySortShortName(chapterSortKind(state.manga.sorting)),
                                            ),
                                            activeFilterCount = activeFilterCount(
                                                listOf(
                                                    state.manga.downloadedFilter,
                                                    state.manga.unreadFilter,
                                                    state.manga.bookmarkedFilter,
                                                ),
                                                scanlatorActive = state.scanlatorFilterActive,
                                                rangeActive = state.chapterRange != null,
                                            ),
                                            enabled = !isAnySelected,
                                            hasItems = chapters.isNotEmpty(),
                                            toolbarBottom = topPadding,
                                            state = toolsRowState,
                                            onClickSort = onSortButtonClicked,
                                            onClickFilter = onFilterButtonClicked,
                                        )
                                    }
                                }

                                item(
                                    key = EntryScreenItem.TRANSLATION_SUMMARY,
                                    contentType = EntryScreenItem.TRANSLATION_SUMMARY,
                                ) {
                                    state.translationSummary?.let { summary ->
                                        val expanded = rememberSaveable { mutableStateOf(false) }
                                        MangaTranslationSummaryCard(
                                            summary = summary,
                                            expanded = expanded.value,
                                            onToggleExpanded = { expanded.value = !expanded.value },
                                        )
                                    }
                                }

                                sharedChapterItems(
                                    manga = state.manga,
                                    chapters = listItem,
                                    resumeChapterId = resumeChapter?.id,
                                    isAnyChapterSelected = chapters.fastAny { it.selected },
                                    chapterSwipeStartAction = chapterSwipeStartAction,
                                    chapterSwipeEndAction = chapterSwipeEndAction,
                                    onChapterClicked = onChapterClicked,
                                    onDownloadChapter = onDownloadChapter,
                                    onChapterSelected = onChapterSelected,
                                    onChapterSwipe = onChapterSwipe,
                                    onTranslationChapter = onTranslationChapter,
                                )
                            }
                        }
                    }
                },
            )
        }
    }
}

private fun MangaScreenModel.State.Success.showsContinue(isAnySelected: Boolean) =
    !isAnySelected && (mangaSourceLink != null || chaptersBeforeRange.fastAny { !it.chapter.read })

@Composable
private fun SharedMangaBottomActionMenu(
    selected: List<ChapterList.Item>,
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    onMultiDeleteClicked: (List<Chapter>) -> Unit,
    fillFraction: Float,
    modifier: Modifier = Modifier,
) {
    EntryBottomActionMenu(
        visible = selected.isNotEmpty(),
        modifier = modifier.fillMaxWidth(fillFraction),
        onBookmarkClicked = {
            onMultiBookmarkClicked.invoke(selected.fastMap { it.chapter }, true)
        }.takeIf { selected.fastAny { !it.chapter.bookmark } },
        onRemoveBookmarkClicked = {
            onMultiBookmarkClicked.invoke(selected.fastMap { it.chapter }, false)
        }.takeIf { selected.fastAll { it.chapter.bookmark } },
        onMarkAsViewedClicked = {
            onMultiMarkAsReadClicked(selected.fastMap { it.chapter }, true)
        }.takeIf { selected.fastAny { !it.chapter.read } },
        onMarkAsUnviewedClicked = {
            onMultiMarkAsReadClicked(selected.fastMap { it.chapter }, false)
        }.takeIf { selected.fastAny { it.chapter.read || it.chapter.lastPageRead > 0L } },
        onMarkPreviousAsViewedClicked = {
            onMarkPreviousAsReadClicked(selected[0].chapter)
        }.takeIf { selected.size == 1 },
        onDownloadClicked = {
            onDownloadChapter!!(selected.toList(), ChapterDownloadAction.START)
        }.takeIf {
            onDownloadChapter != null && selected.fastAny { it.downloadState != MangaDownload.State.DOWNLOADED }
        },
        onDeleteClicked = {
            onMultiDeleteClicked(selected.fastMap { it.chapter })
        }.takeIf {
            selected.fastAny { it.downloadState == MangaDownload.State.DOWNLOADED }
        },
        isManga = true,
    )
}

private fun LazyListScope.sharedChapterItems(
    manga: Manga,
    chapters: List<ChapterList>,
    resumeChapterId: Long?,
    isAnyChapterSelected: Boolean,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    onChapterSelected: (ChapterList.Item, Boolean, Boolean, Boolean) -> Unit,
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,
    onTranslationChapter: ((ChapterList.Item, ChapterTranslationAction) -> Unit)?,
) {
    items(
        items = chapters,
        key = { item ->
            when (item) {
                is ChapterList.MissingCount -> "missing-count-${item.id}"
                is ChapterList.Item -> "chapter-${item.id}"
            }
        },
        contentType = { EntryScreenItem.ITEM },
    ) { item ->
        val haptic = LocalHapticFeedback.current
        val rowModifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)

        when (item) {
            is ChapterList.MissingCount -> {
                MissingItemCountListItem(count = item.count, modifier = rowModifier)
            }
            is ChapterList.Item -> {
                val progressSource = item.downloadProgressSource
                val progress by progressSource?.flow?.collectAsStateWithLifecycle(initialValue = progressSource.value)
                    ?: rememberUpdatedState(item.downloadProgress)
                MangaChapterListItem(
                    modifier = rowModifier,
                    title = chapterTitle(item.ownerManga ?: manga, item.chapter),
                    date = relativeDateTimeText(item.chapter.dateUpload),
                    readProgress = item.chapter.lastPageRead
                        .takeIf { !item.chapter.read && it > 0L }
                        ?.let {
                            stringResource(
                                MR.strings.chapter_progress,
                                it + 1,
                            )
                        },
                    isResumeTarget = item.chapter.id == resumeChapterId,
                    scanlator = listOfNotNull(
                        item.chapter.scanlator?.takeIf { it.isNotBlank() },
                        item.sourceLabel(),
                    ).joinToString(" · ").takeIf { it.isNotBlank() },
                    read = item.chapter.read,
                    bookmark = item.chapter.bookmark,
                    selected = item.selected,
                    downloadIndicatorEnabled = !isAnyChapterSelected &&
                        !(item.ownerManga?.isLocal() ?: manga.isLocal()),
                    downloadStateProvider = { item.downloadState },
                    downloadProgressProvider = { progress },
                    downloadPaused = item.downloadPaused,
                    chapterSwipeStartAction = chapterSwipeStartAction,
                    chapterSwipeEndAction = chapterSwipeEndAction,
                    onLongClick = {
                        onChapterSelected(item, !item.selected, true, true)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onClick = {
                        onChapterItemClick(
                            chapterItem = item,
                            isAnyChapterSelected = isAnyChapterSelected,
                            onToggleSelection = { onChapterSelected(item, !item.selected, true, false) },
                            onChapterClicked = onChapterClicked,
                        )
                    },
                    onDownloadClick = if (onDownloadChapter != null) {
                        { onDownloadChapter(listOf(item), it) }
                    } else {
                        null
                    },
                    onChapterSwipe = {
                        onChapterSwipe(item, it)
                    },
                    translationState = item.translationState,
                    onTranslationClick = if (onTranslationChapter != null) {
                        { onTranslationChapter(item, it) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun chapterTitle(manga: Manga, chapter: Chapter): String {
    return if (manga.displayMode == Manga.CHAPTER_DISPLAY_NUMBER) {
        stringResource(MR.strings.display_mode_chapter, formatChapterNumber(chapter.chapterNumber))
    } else {
        chapter.name
    }
}

private fun onChapterItemClick(
    chapterItem: ChapterList.Item,
    isAnyChapterSelected: Boolean,
    onToggleSelection: (Boolean) -> Unit,
    onChapterClicked: (Chapter) -> Unit,
) {
    when {
        chapterItem.selected -> onToggleSelection(false)
        isAnyChapterSelected -> onToggleSelection(true)
        else -> onChapterClicked(chapterItem.chapter)
    }
}
