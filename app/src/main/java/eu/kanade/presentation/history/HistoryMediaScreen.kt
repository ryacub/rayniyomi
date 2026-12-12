package eu.kanade.presentation.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.browse.browseCardGap
import eu.kanade.presentation.browse.browseGroupedSection
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.MediaChip
import eu.kanade.presentation.components.MediaChipRow
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.util.animateItemFastScroll
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.formatEpisodeNumber
import eu.kanade.tachiyomi.ui.history.HistoryDateGroup
import eu.kanade.tachiyomi.ui.history.HistoryEntry
import eu.kanade.tachiyomi.ui.history.HistoryMedia
import eu.kanade.tachiyomi.util.lang.toTimestampString
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import java.util.Date

@Composable
fun HistoryMediaScreen(
    media: HistoryMedia,
    onSelectMedia: (HistoryMedia) -> Unit,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    groups: List<HistoryDateGroup>?,
    snackbarHostState: SnackbarHostState,
    onClickCover: (HistoryEntry) -> Unit,
    onClickResume: (HistoryEntry) -> Unit,
    onClickFavorite: (HistoryEntry) -> Unit,
    onClickDelete: (HistoryEntry) -> Unit,
    onClickClearHistory: () -> Unit,
) {
    Scaffold(
        topBar = {
            AppBar(
                title = stringResource(MR.strings.history),
                actions = {
                    AppBarActions(
                        listOfNotNull(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_search),
                                icon = Icons.Outlined.Search,
                                onClick = { onSearchQueryChange("") },
                            ).takeIf { searchQuery == null },
                            AppBar.Action(
                                title = stringResource(MR.strings.pref_clear_history),
                                icon = Icons.Outlined.DeleteSweep,
                                onClick = onClickClearHistory,
                            ),
                        ).toImmutableList(),
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        val layoutDirection = LocalLayoutDirection.current
        Column(
            modifier = Modifier.padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(layoutDirection),
                end = contentPadding.calculateEndPadding(layoutDirection),
            ).consumeWindowInsets(contentPadding),
        ) {
            if (searchQuery != null) {
                HistorySearchField(query = searchQuery, onQueryChange = onSearchQueryChange)
            }
            MediaChipRow(chips = historyChips(), selected = media, onSelect = onSelectMedia)
            HistoryGroups(
                groups = groups,
                emptyMessage = emptyMessage(media, searchQuery),
                bottomPadding = contentPadding.calculateBottomPadding(),
                onClickCover = onClickCover,
                onClickResume = onClickResume,
                onClickFavorite = onClickFavorite,
                onClickDelete = onClickDelete,
            )
        }
    }
}

@Composable
private fun historyChips(): List<MediaChip<HistoryMedia>> = listOf(
    MediaChip(HistoryMedia.ALL, stringResource(AYMR.strings.label_all), Icons.Outlined.Layers),
    MediaChip(HistoryMedia.ANIME, stringResource(AYMR.strings.label_anime), Icons.Outlined.PlayCircle),
    MediaChip(HistoryMedia.MANGA, stringResource(AYMR.strings.label_manga), Icons.Outlined.Book),
)

private fun emptyMessage(media: HistoryMedia, searchQuery: String?): StringResource = when {
    !searchQuery.isNullOrEmpty() -> MR.strings.no_results_found
    media == HistoryMedia.ALL -> AYMR.strings.information_no_recent_history
    media == HistoryMedia.ANIME -> AYMR.strings.information_no_recent_anime
    else -> MR.strings.information_no_recent_manga
}

@Composable
private fun HistoryGroups(
    groups: List<HistoryDateGroup>?,
    emptyMessage: StringResource,
    bottomPadding: Dp,
    onClickCover: (HistoryEntry) -> Unit,
    onClickResume: (HistoryEntry) -> Unit,
    onClickFavorite: (HistoryEntry) -> Unit,
    onClickDelete: (HistoryEntry) -> Unit,
) {
    when {
        groups == null -> LoadingScreen()
        groups.isEmpty() -> EmptyScreen(stringRes = emptyMessage)
        else -> FastScrollLazyColumn(
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = bottomPadding + 12.dp),
            verticalArrangement = Arrangement.spacedBy(browseCardGap),
        ) {
            groups.forEach { group ->
                browseGroupedSection(
                    groupKey = "history-${group.date.toEpochDay()}",
                    header = { relativeDateText(group.date) },
                    rows = group.entries,
                    rowKey = HistoryEntry::key,
                    itemModifier = { Modifier.animateItemFastScroll() },
                ) { entry ->
                    HistoryEntryRow(
                        entry = entry,
                        onClickCover = { onClickCover(entry) },
                        onClickResume = { onClickResume(entry) },
                        onClickFavorite = { onClickFavorite(entry) },
                        onClickDelete = { onClickDelete(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryEntryRow(
    entry: HistoryEntry,
    onClickCover: () -> Unit,
    onClickResume: () -> Unit,
    onClickFavorite: () -> Unit,
    onClickDelete: () -> Unit,
) {
    val time = remember(entry.timestamp) { Date(entry.timestamp).toTimestampString() }
    when (entry) {
        is HistoryEntry.Anime -> HistoryCardRow(
            title = entry.history.title,
            coverData = entry.history.coverData,
            details = entry.history.episodeNumber.takeIf { it > -1 }
                ?.let { "${stringResource(AYMR.strings.library_hero_episode_number, formatEpisodeNumber(it))} • $time" }
                ?: time,
            inLibrary = entry.history.coverData.isAnimeFavorite,
            onClickCover = onClickCover,
            onClickResume = onClickResume,
            onClickFavorite = onClickFavorite,
            onClickDelete = onClickDelete,
        )
        is HistoryEntry.Manga -> HistoryCardRow(
            title = entry.history.title,
            coverData = entry.history.coverData,
            details = entry.history.chapterNumber.takeIf { it > -1 }
                ?.let { "${stringResource(AYMR.strings.library_hero_chapter_number, formatChapterNumber(it))} • $time" }
                ?: time,
            inLibrary = entry.history.coverData.isMangaFavorite,
            onClickCover = onClickCover,
            onClickResume = onClickResume,
            onClickFavorite = onClickFavorite,
            onClickDelete = onClickDelete,
        )
    }
}

@Composable
private fun HistorySearchField(
    query: String,
    onQueryChange: (String?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    if (!LocalInspectionMode.current) {
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    }
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 4.dp)
            .height(52.dp)
            .focusRequester(focusRequester)
            .background(colors.surfaceContainer, CircleShape)
            .border(1.dp, colors.outlineVariant, CircleShape),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier.fillMaxWidth().height(52.dp).padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(MR.strings.action_search),
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                IconButton(onClick = { onQueryChange(null) }) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(AYMR.strings.action_clear_search),
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
        },
    )
}
