package mihon.feature.upcoming.anime

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActionButton
import eu.kanade.presentation.components.CategoryFilterEmptyPage
import eu.kanade.presentation.components.filterActionCount
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.core.common.Constants
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.coroutines.launch
import mihon.feature.upcoming.components.UpcomingItem
import mihon.feature.upcoming.components.calendar.Calendar
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.TwoPanelBox
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.theme.active
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun UpcomingAnimeScreenContent(
    state: UpcomingAnimeScreenModel.State,
    hasActiveFilters: Boolean,
    setSelectedYearMonth: (YearMonth) -> Unit,
    onClickUpcoming: (anime: Anime) -> Unit,
    onShowFilterDialog: () -> Unit,
    modifier: Modifier = Modifier,
    newUi: Boolean = false,
    filterCount: Int = 0,
    onClearFilters: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val onClickDay: (LocalDate, Int) -> Unit = { date, offset ->
        state.headerIndexes[date]?.let {
            scope.launch {
                listState.animateScrollToItem(it + offset)
            }
        }
    }
    Scaffold(
        topBar = {
            UpcomingToolbar(
                hasActiveFilters = hasActiveFilters,
                onShowFilterDialog = onShowFilterDialog,
                newUi = newUi,
                filterCount = filterCount,
            )
        },
        modifier = modifier,
    ) { paddingValues ->
        if (state.items.isEmpty() && hasActiveFilters && newUi) {
            CategoryFilterEmptyPage(
                text = stringResource(AYMR.strings.upcoming_filter_empty),
                onClearFilters = onClearFilters,
                modifier = Modifier.padding(paddingValues),
            )
        } else if (state.items.isEmpty() && hasActiveFilters) {
            EmptyScreen(
                stringRes = MR.strings.error_no_match,
                modifier = Modifier.padding(paddingValues),
            )
        } else if (isTabletUi()) {
            UpcomingAnimeScreenLargeImpl(
                listState = listState,
                items = state.items,
                events = state.events,
                paddingValues = paddingValues,
                selectedYearMonth = state.selectedYearMonth,
                setSelectedYearMonth = setSelectedYearMonth,
                onClickDay = { onClickDay(it, 0) },
                onClickUpcoming = onClickUpcoming,
            )
        } else {
            UpcomingAnimeScreenSmallImpl(
                listState = listState,
                items = state.items,
                events = state.events,
                paddingValues = paddingValues,
                selectedYearMonth = state.selectedYearMonth,
                setSelectedYearMonth = setSelectedYearMonth,
                onClickDay = { onClickDay(it, 1) },
                onClickUpcoming = onClickUpcoming,
            )
        }
    }
}

@Composable
private fun UpcomingToolbar(
    hasActiveFilters: Boolean,
    onShowFilterDialog: () -> Unit,
    newUi: Boolean,
    filterCount: Int,
) {
    val navigator = LocalNavigator.currentOrThrow
    val uriHandler = LocalUriHandler.current

    AppBar(
        title = stringResource(MR.strings.label_upcoming),
        navigateUp = navigator::pop,
        actions = {
            AppBarActionButton(
                AppBar.Action(
                    title = stringResource(MR.strings.action_filter),
                    icon = Icons.Outlined.FilterList,
                    iconTint = if (hasActiveFilters && !newUi) MaterialTheme.colorScheme.active else null,
                    onClick = onShowFilterDialog,
                    count = if (newUi) filterActionCount(filterCount) else null,
                ),
            )
            IconButton(onClick = { uriHandler.openUri(Constants.URL_HELP_UPCOMING) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = stringResource(MR.strings.upcoming_guide),
                )
            }
        },
    )
}

@Composable
private fun DateHeading(
    date: LocalDate,
    animeCount: Int,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = relativeDateText(date),
            modifier = Modifier
                .padding(MaterialTheme.padding.small)
                .padding(start = MaterialTheme.padding.small),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
        )
        Badge(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Text("$animeCount")
        }
    }
}

@Composable
private fun UpcomingAnimeScreenSmallImpl(
    listState: LazyListState,
    items: ImmutableList<UpcomingAnimeUIModel>,
    events: ImmutableMap<LocalDate, Int>,
    paddingValues: PaddingValues,
    selectedYearMonth: YearMonth,
    setSelectedYearMonth: (YearMonth) -> Unit,
    onClickDay: (LocalDate) -> Unit,
    onClickUpcoming: (anime: Anime) -> Unit,
) {
    FastScrollLazyColumn(
        contentPadding = paddingValues,
        state = listState,
    ) {
        item(key = "upcoming-calendar") {
            Calendar(
                selectedYearMonth = selectedYearMonth,
                events = events,
                setSelectedYearMonth = setSelectedYearMonth,
                onClickDay = onClickDay,
            )
        }
        items(
            items = items,
            key = {
                when (it) {
                    is UpcomingAnimeUIModel.Header -> "upcoming-header-${it.date.toEpochDay()}"
                    is UpcomingAnimeUIModel.Item -> "upcoming-anime-${it.anime.id}"
                }
            },
            contentType = {
                when (it) {
                    is UpcomingAnimeUIModel.Header -> "header"
                    is UpcomingAnimeUIModel.Item -> "item"
                }
            },
        ) { item ->
            when (item) {
                is UpcomingAnimeUIModel.Item -> {
                    UpcomingItem(
                        coverData = item.anime.asAnimeCover(),
                        title = item.anime.title,
                        onClick = { onClickUpcoming(item.anime) },
                    )
                }
                is UpcomingAnimeUIModel.Header -> {
                    DateHeading(
                        date = item.date,
                        animeCount = item.animeCount,
                    )
                }
            }
        }
    }
}

@Composable
private fun UpcomingAnimeScreenLargeImpl(
    listState: LazyListState,
    items: ImmutableList<UpcomingAnimeUIModel>,
    events: ImmutableMap<LocalDate, Int>,
    paddingValues: PaddingValues,
    selectedYearMonth: YearMonth,
    setSelectedYearMonth: (YearMonth) -> Unit,
    onClickDay: (LocalDate) -> Unit,
    onClickUpcoming: (anime: Anime) -> Unit,
) {
    TwoPanelBox(
        modifier = Modifier.padding(paddingValues),
        startContent = {
            Calendar(
                selectedYearMonth = selectedYearMonth,
                events = events,
                setSelectedYearMonth = setSelectedYearMonth,
                onClickDay = onClickDay,
            )
        },
        endContent = {
            FastScrollLazyColumn(state = listState) {
                items(
                    items = items,
                    key = {
                        when (it) {
                            is UpcomingAnimeUIModel.Header -> "upcoming-header-${it.date.toEpochDay()}"
                            is UpcomingAnimeUIModel.Item -> "upcoming-anime-${it.anime.id}"
                        }
                    },
                    contentType = {
                        when (it) {
                            is UpcomingAnimeUIModel.Header -> "header"
                            is UpcomingAnimeUIModel.Item -> "item"
                        }
                    },
                ) { item ->
                    when (item) {
                        is UpcomingAnimeUIModel.Item -> {
                            UpcomingItem(
                                coverData = item.anime.asAnimeCover(),
                                title = item.anime.title,
                                onClick = { onClickUpcoming(item.anime) },
                            )
                        }
                        is UpcomingAnimeUIModel.Header -> {
                            DateHeading(
                                date = item.date,
                                animeCount = item.animeCount,
                            )
                        }
                    }
                }
            }
        },
    )
}
