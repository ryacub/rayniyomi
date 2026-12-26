package eu.kanade.presentation.browse.globalsearch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.browse.BrowseChipKind
import eu.kanade.presentation.browse.BrowseRedesignChip
import eu.kanade.presentation.browse.BrowseSourceIcon
import eu.kanade.presentation.browse.InLibraryBadge
import eu.kanade.presentation.browse.browseCardShape
import eu.kanade.presentation.browse.icon
import eu.kanade.presentation.entries.components.ItemCover
import eu.kanade.presentation.library.components.CommonEntryItemDefaults
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.util.LibraryTransitionCover
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchMedia
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchScreenModel
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchSourceFilter
import eu.kanade.tachiyomi.ui.browse.globalsearch.SearchResult
import eu.kanade.tachiyomi.ui.browse.globalsearch.SearchSource
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.entries.EntryCover
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.domain.source.manga.model.StubMangaSource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.entries.anime.LocalAnimeSource
import tachiyomi.source.local.entries.manga.LocalMangaSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchRedesignScreen(
    state: GlobalSearchScreenModel.State,
    navigateUp: () -> Unit,
    onChangeSearchQuery: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onChangeMedia: (GlobalSearchMedia) -> Unit,
    onChangeSourceFilter: (GlobalSearchSourceFilter) -> Unit,
    onToggleResults: () -> Unit,
    animeState: @Composable (Anime) -> State<Anime>,
    mangaState: @Composable (Manga) -> State<Manga>,
    onClickSource: (SearchSource) -> Unit,
    onRetrySource: (SearchSource) -> Unit,
    onWebViewSource: (SearchSource) -> Unit,
    onClickAnime: (Anime) -> Unit,
    onClickManga: (Manga) -> Unit,
    onLongClickAnime: (Anime) -> Unit = onClickAnime,
    onLongClickManga: (Manga) -> Unit = onClickManga,
    showMediaChips: Boolean = true,
    originSourceId: Long? = null,
) {
    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                GlobalSearchTopBar(
                    query = state.searchQuery.orEmpty(),
                    progress = state.progress,
                    total = state.total,
                    navigateUp = navigateUp,
                    onChangeQuery = onChangeSearchQuery,
                    onSearch = onSearch,
                )
                GlobalSearchChipRows(
                    media = state.media,
                    showMediaChips = showMediaChips,
                    sourceFilter = state.sourceFilter,
                    onlyShowHasResults = state.onlyShowHasResults,
                    onChangeMedia = onChangeMedia,
                    onChangeSourceFilter = onChangeSourceFilter,
                    onToggleResults = onToggleResults,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
    ) { contentPadding ->
        if (!state.hasSearched) {
            GlobalSearchHint(contentPadding)
        } else {
            LazyColumn(
                modifier = Modifier.consumeWindowInsets(contentPadding).imePadding(),
                contentPadding = contentPadding,
            ) {
                state.filteredItems.forEach { (source, result) ->
                    item(key = "${source.media}-${source.id}") {
                        GlobalSearchResultCard(
                            modifier = Modifier.animateItem(),
                            source = source,
                            showMedia = state.media == GlobalSearchMedia.ALL,
                            isOrigin = originSourceId != null && source.id == originSourceId,
                            result = result,
                            animeState = animeState,
                            mangaState = mangaState,
                            onClickSource = { onClickSource(source) },
                            onRetry = { onRetrySource(source) },
                            onWebView = { onWebViewSource(source) },
                            onClickAnime = onClickAnime,
                            onClickManga = onClickManga,
                            onLongClickAnime = onLongClickAnime,
                            onLongClickManga = onLongClickManga,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlobalSearchTopBar(
    query: String,
    progress: Int,
    total: Int,
    navigateUp: () -> Unit,
    onChangeQuery: (String?) -> Unit,
    onSearch: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        if (query.isEmpty()) focusRequester.requestFocus()
    }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                )
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = navigateUp) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(MR.strings.action_bar_up_description),
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onChangeQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (query.isNotBlank()) {
                            onSearch(query)
                            focusManager.clearFocus()
                            keyboard?.hide()
                        }
                    },
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .focusRequester(focusRequester)
                    .background(colors.surfaceContainer, CircleShape)
                    .border(BorderStroke(1.dp, colors.outlineVariant), CircleShape),
                decorationBox = { innerTextField ->
                    Row(
                        modifier = Modifier.fillMaxSize().padding(start = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 12.dp),
                            tint = colors.onSurfaceVariant,
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(MR.strings.action_search_hint),
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        }
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onChangeQuery("") }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(MR.strings.action_reset),
                                    tint = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                },
            )
        }
        if (progress in 1..<total) {
            LinearProgressIndicator(
                progress = { progress / total.toFloat() },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(4.dp),
            )
        }
    }
}

@Composable
private fun GlobalSearchChipRows(
    media: GlobalSearchMedia,
    showMediaChips: Boolean,
    sourceFilter: GlobalSearchSourceFilter,
    onlyShowHasResults: Boolean,
    onChangeMedia: (GlobalSearchMedia) -> Unit,
    onChangeSourceFilter: (GlobalSearchSourceFilter) -> Unit,
    onToggleResults: () -> Unit,
) {
    val horizontalInsets = WindowInsets.displayCutout.union(WindowInsets.navigationBars)
        .only(WindowInsetsSides.Horizontal)
    Column(
        modifier = Modifier.windowInsetsPadding(horizontalInsets),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showMediaChips) {
            ChipRow {
                MediaChip(
                    AYMR.strings.label_all,
                    AYMR.strings.global_search_media_all,
                    media == GlobalSearchMedia.ALL,
                    icon = BrowseMedia.ALL.icon(),
                    onClick = { onChangeMedia(GlobalSearchMedia.ALL) },
                )
                MediaChip(
                    AYMR.strings.label_anime,
                    AYMR.strings.global_search_media_anime,
                    media == GlobalSearchMedia.ANIME,
                    icon = BrowseMedia.ANIME.icon(),
                    onClick = { onChangeMedia(GlobalSearchMedia.ANIME) },
                )
                MediaChip(
                    AYMR.strings.label_manga,
                    AYMR.strings.global_search_media_manga,
                    media == GlobalSearchMedia.MANGA,
                    icon = BrowseMedia.MANGA.icon(),
                    onClick = { onChangeMedia(GlobalSearchMedia.MANGA) },
                )
            }
        }
        ChipRow {
            MediaChip(
                AYMR.strings.global_search_pinned_sources,
                AYMR.strings.global_search_pinned_sources_only,
                sourceFilter == GlobalSearchSourceFilter.PinnedOnly,
                onClick = { onChangeSourceFilter(GlobalSearchSourceFilter.PinnedOnly) },
            )
            MediaChip(
                AYMR.strings.global_search_all_sources,
                AYMR.strings.global_search_all_sources,
                sourceFilter == GlobalSearchSourceFilter.All,
                onClick = { onChangeSourceFilter(GlobalSearchSourceFilter.All) },
            )
            VerticalDivider(modifier = Modifier.height(32.dp))
            MediaChip(
                MR.strings.has_results,
                MR.strings.has_results,
                onlyShowHasResults,
                onClick = onToggleResults,
                kind = BrowseChipKind.TOGGLE,
            )
        }
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

@Composable
private fun MediaChip(
    label: StringResource,
    description: StringResource,
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    kind: BrowseChipKind = BrowseChipKind.CHOICE,
) {
    val talkBackName = stringResource(description)
    BrowseRedesignChip(
        label = stringResource(label),
        selected = selected,
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = talkBackName },
        icon = icon,
        kind = kind,
    )
}

@Composable
private fun GlobalSearchHint(contentPadding: PaddingValues) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(top = 96.dp, start = 32.dp, end = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(AYMR.strings.global_search_hint_title),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(AYMR.strings.global_search_hint_body),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private const val ORIGIN_MARKER = "▶ "

@Composable
private fun GlobalSearchResultCard(
    modifier: Modifier,
    source: SearchSource,
    showMedia: Boolean,
    isOrigin: Boolean,
    result: SearchResult,
    animeState: @Composable (Anime) -> State<Anime>,
    mangaState: @Composable (Manga) -> State<Manga>,
    onClickSource: () -> Unit,
    onRetry: () -> Unit,
    onWebView: () -> Unit,
    onClickAnime: (Anime) -> Unit,
    onClickManga: (Manga) -> Unit,
    onLongClickAnime: (Anime) -> Unit,
    onLongClickManga: (Manga) -> Unit,
) {
    val language = LocaleHelper.getLocalizedDisplayName(source.lang)
    val subtitle = if (showMedia) {
        val mediaLabel = stringResource(
            if (source.media == GlobalSearchMedia.ANIME) AYMR.strings.label_anime else AYMR.strings.label_manga,
        )
        stringResource(AYMR.strings.global_search_source_subtitle, mediaLabel, language)
    } else {
        language
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp),
        shape = browseCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClickSource)
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BrowseSourceIcon(
                    key = "${source.media}-${source.id}",
                    isLocal = source.isLocal(),
                    isStub = source.isStub(),
                    loadIcon = {
                        when (source) {
                            is SearchSource.Anime -> appGraph.animeExtensionManager.getAppIconForSource(source.id)
                            is SearchSource.Manga -> appGraph.mangaExtensionManager.getAppIconForSource(source.id)
                        }
                    },
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOrigin) "$ORIGIN_MARKER${source.name}" else source.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onClickSource) {
                    Icon(imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                }
            }
            when (result) {
                SearchResult.Loading -> Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
                is SearchResult.AnimeSuccess -> CoverRow(isEmpty = result.result.isEmpty()) {
                    items(result.result) { anime ->
                        val current by animeState(anime)
                        SearchCoverItem(
                            title = current.title,
                            cover = current.asAnimeCover(),
                            isFavorite = current.favorite,
                            onClick = { onClickAnime(current) },
                            onLongClick = { onLongClickAnime(current) },
                        )
                    }
                }
                is SearchResult.MangaSuccess -> CoverRow(isEmpty = result.result.isEmpty()) {
                    items(result.result) { manga ->
                        val current by mangaState(manga)
                        SearchCoverItem(
                            title = current.title,
                            cover = current.asMangaCover(),
                            isFavorite = current.favorite,
                            onClick = { onClickManga(current) },
                            onLongClick = { onLongClickManga(current) },
                        )
                    }
                }
                is SearchResult.Error -> SearchErrorRow(
                    message = result.throwable.message,
                    onRetry = onRetry,
                    onOpenInWebView = onWebView.takeIf { source.isHttp() },
                )
            }
        }
    }
}

@Composable
private fun CoverRow(isEmpty: Boolean, content: LazyListScope.() -> Unit) {
    if (isEmpty) {
        Text(
            text = stringResource(MR.strings.no_results_found),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        return
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SearchCoverItem(
    title: String,
    cover: EntryCover,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val inLibraryLabel = if (isFavorite) stringResource(MR.strings.in_library) else null
    Column(
        modifier = Modifier
            .width(104.dp)
            .semantics { if (inLibraryLabel != null) stateDescription = inLibraryLabel }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(ItemCover.Book.ratio)) {
            LibraryTransitionCover(
                data = cover,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (isFavorite) CommonEntryItemDefaults.BrowseFavoriteCoverAlpha else 1f),
                source = true,
            )
            Row(modifier = Modifier.padding(4.dp).align(Alignment.TopStart)) {
                InLibraryBadge(enabled = isFavorite)
            }
        }
        Text(
            text = title,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun SearchErrorRow(
    message: String?,
    onRetry: () -> Unit,
    onOpenInWebView: (() -> Unit)?,
) {
    val error = MaterialTheme.colorScheme.error
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(imageVector = Icons.Outlined.Error, contentDescription = null, tint = error)
        Text(
            text = message ?: stringResource(MR.strings.unknown_error),
            color = error,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRetry) { Text(stringResource(MR.strings.action_retry)) }
            if (onOpenInWebView != null) {
                TextButton(onClick = onOpenInWebView) { Text(stringResource(MR.strings.action_open_in_web_view)) }
            }
        }
    }
}

private fun SearchSource.isHttp(): Boolean = when (this) {
    is SearchSource.Anime -> source is AnimeHttpSource
    is SearchSource.Manga -> source is HttpSource
}

private fun SearchSource.isLocal(): Boolean = when (this) {
    is SearchSource.Anime -> id == LocalAnimeSource.ID
    is SearchSource.Manga -> id == LocalMangaSource.ID
}

private fun SearchSource.isStub(): Boolean = when (this) {
    is SearchSource.Anime -> source is StubAnimeSource
    is SearchSource.Manga -> source is StubMangaSource
}

@PreviewLightDark
@Composable
private fun GlobalSearchHintPreview() {
    TachiyomiPreviewTheme {
        GlobalSearchRedesignScreen(
            state = GlobalSearchScreenModel.State(),
            navigateUp = {},
            onChangeSearchQuery = {},
            onSearch = {},
            onChangeMedia = {},
            onChangeSourceFilter = {},
            onToggleResults = {},
            animeState = { remember(it) { mutableStateOf(it) } },
            mangaState = { remember(it) { mutableStateOf(it) } },
            onClickSource = {},
            onRetrySource = {},
            onWebViewSource = {},
            onClickAnime = {},
            onClickManga = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun SearchErrorRowPreview() {
    TachiyomiPreviewTheme {
        SearchErrorRow(message = "HTTP error 403", onRetry = {}, onOpenInWebView = {})
    }
}

@PreviewLightDark
@Composable
private fun NoResultsPreview() {
    TachiyomiPreviewTheme {
        CoverRow(isEmpty = true) {}
    }
}

@PreviewLightDark
@Composable
private fun GlobalSearchTopBarPreview() {
    TachiyomiPreviewTheme {
        GlobalSearchTopBar(
            query = "one piece",
            progress = 2,
            total = 5,
            navigateUp = {},
            onChangeQuery = {},
            onSearch = {},
        )
    }
}
