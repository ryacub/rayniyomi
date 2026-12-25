package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import coil3.ColorImage
import coil3.ImageLoader
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import coil3.compose.asPainter
import coil3.decode.DataSource
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.NullRequestData
import coil3.request.NullRequestDataException
import coil3.request.SuccessResult
import eu.kanade.presentation.components.SettingsSheetBody
import eu.kanade.presentation.components.TabbedSettingsSheetContent
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.presentation.library.anime.animeLibrarySortChoices
import eu.kanade.presentation.library.manga.mangaLibrarySortChoices
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

private const val PREVIEW_COVER = "preview-cover"

// 2026-01-15 12:00 UTC, so a time zone does not change the shown day.
private const val PREVIEW_DATE = 1_768_478_400_000L
private const val DAY_MILLIS = 86_400_000L

private val previewTitles = listOf("Last Train", "North Road", "Night Shift", "Salt and Iron", "Harbor")

private fun previewStrip(reason: (index: Int) -> SortReason): List<LibraryStripItem> {
    return previewTitles.mapIndexed { index, title ->
        LibraryStripItem(id = index.toLong(), cover = PREVIEW_COVER, title = title, reason = reason(index))
    }
}

@Composable
private fun previewFilters(
    downloaded: TriState = TriState.DISABLED,
    unread: TriState = TriState.DISABLED,
    completed: TriState = TriState.DISABLED,
    downloadLocked: Boolean = false,
): List<LibraryFilterItem> = listOf(
    LibraryFilterItem(
        name = stringResource(MR.strings.label_downloaded),
        icon = Icons.Outlined.FileDownload,
        state = downloaded,
        onStateChange = { _: TriState -> }.takeUnless { downloadLocked },
    ),
    LibraryFilterItem(stringResource(MR.strings.action_filter_unread), Icons.Outlined.Visibility, unread) {},
    LibraryFilterItem(stringResource(MR.strings.label_started), Icons.Outlined.PlayArrow, TriState.DISABLED) {},
    LibraryFilterItem(
        stringResource(MR.strings.action_filter_bookmarked),
        Icons.Outlined.BookmarkBorder,
        TriState.DISABLED,
    ) {},
    LibraryFilterItem(stringResource(MR.strings.completed), Icons.Outlined.DoneAll, completed) {},
    LibraryFilterItem(
        stringResource(MR.strings.action_filter_interval_custom),
        Icons.Outlined.Update,
        TriState.DISABLED,
    ) {},
)

private fun previewTracker(name: String) = LibraryFilterItem(name, Icons.Outlined.StarOutline, TriState.DISABLED) {}

@Composable
private fun MangaSortPreviewPage(
    strip: List<LibraryStripItem> = previewStrip { SortReason.Date(PREVIEW_DATE - it * DAY_MILLIS) },
    selected: MangaLibrarySort.Type = MangaLibrarySort.Type.LastRead,
    descending: Boolean = true,
    resetEnabled: Boolean = true,
) {
    LibrarySortPage(
        strip = strip,
        choices = mangaLibrarySortChoices(hasTracker = true),
        selected = selected,
        descending = descending,
        resetEnabled = resetEnabled,
        onReset = {},
        onSelect = {},
    )
}

@Composable
private fun LibrarySheetPreviewFrame(
    page: Int,
    activeFilters: Int,
    fontScale: Float,
    content: @Composable (page: Int) -> Unit,
) {
    TachiyomiPreviewTheme {
        val density = LocalDensity.current
        // A flat color stands for the cover, so a preview makes no network call.
        val coverColor = MaterialTheme.colorScheme.primaryContainer.toArgb()
        // The preview is 320 dp wide, so the density makes room for the width of the sheet.
        CompositionLocalProvider(
            LocalDensity provides Density(density.density * 320f / 411, fontScale),
            LocalInspectionMode provides true,
            LocalAsyncImagePreviewHandler provides object : AsyncImagePreviewHandler {
                override suspend fun handle(imageLoader: ImageLoader, request: ImageRequest): AsyncImagePainter.State {
                    // A missing cover is an error, so the card applies its badge correction as in the app.
                    return if (request.data == NullRequestData) {
                        AsyncImagePainter.State.Error(null, ErrorResult(null, request, NullRequestDataException()))
                    } else {
                        val image = ColorImage(coverColor)
                        AsyncImagePainter.State.Success(
                            image.asPainter(request.context),
                            SuccessResult(image, request, DataSource.MEMORY),
                        )
                    }
                }
            },
        ) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                // 78% of an 891 dp high screen, as the real sheet.
                Column(Modifier.heightIn(max = 695.dp)) {
                    SettingsSheetBody(footer = null, coverPage = null, coverPageVisible = false) {
                        TabbedSettingsSheetContent(
                            tabTitles = persistentListOf(
                                stringResource(MR.strings.action_filter),
                                stringResource(MR.strings.action_sort),
                                stringResource(MR.strings.action_display),
                            ),
                            pagerState = rememberPagerState(initialPage = page) { 3 },
                            hasFooter = false,
                            tabBadgeCounts = persistentListOf(activeFilters, null, null),
                            unselectedTabColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            fixedHeight = true,
                            largeTextLayout = true,
                        ) { current ->
                            EntrySheetPageColumn { content(current) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibrarySheetPreview(
    page: Int,
    filters: List<LibraryFilterItem> = previewFilters(),
    trackers: List<LibraryFilterItem> = listOf(previewTracker("MyAnimeList")),
    displayMode: LibraryDisplayMode = LibraryDisplayMode.CardGrid,
    listSize: Int = 0,
    fontScale: Float = 1f,
    count: ShownCount = ShownCount(shown = 9, total = 48),
    covers: ImmutableList<Any> = persistentListOf(PREVIEW_COVER, PREVIEW_COVER, PREVIEW_COVER),
    sortPage: @Composable () -> Unit = { MangaSortPreviewPage() },
) {
    val preferences = LibraryPreferences(
        InMemoryPreferenceStore(
            sequenceOf(InMemoryPreferenceStore.InMemoryPreference("pref_library_list_size_key", listSize, 0)),
        ),
    )
    LibrarySheetPreviewFrame(
        page = page,
        activeFilters = activeFilterCount((filters + trackers).map { it.state }),
        fontScale = fontScale,
    ) { current ->
        when (current) {
            0 -> LibraryFilterPage(
                count = count,
                filters = filters,
                trackers = trackers,
                onReset = {},
            )
            1 -> sortPage()
            2 -> LibraryDisplayPage(
                libraryPreferences = preferences,
                displayMode = displayMode,
                portraitColumns = preferences.mangaPortraitColumns(),
                landscapeColumns = preferences.mangaLandscapeColumns(),
                unviewedName = stringResource(MR.strings.action_filter_unread),
                covers = covers,
                onSelectDisplayMode = {},
                onReset = {},
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun LibrarySheetFilterPreview() {
    LibrarySheetPreview(
        page = 0,
        filters = previewFilters(unread = TriState.ENABLED_IS, completed = TriState.ENABLED_NOT),
    )
}

@PreviewLightDark
@Composable
private fun LibrarySheetTwoTrackersPreview() {
    LibrarySheetPreview(
        page = 0,
        filters = previewFilters(downloaded = TriState.ENABLED_IS, downloadLocked = true),
        trackers = listOf(previewTracker("MyAnimeList"), previewTracker("AniList")),
    )
}

@PreviewLightDark
@Composable
private fun LibrarySheetSortPreview() {
    LibrarySheetPreview(page = 1)
}

@PreviewLightDark
@Composable
private fun LibrarySheetAnimeSortPreview() {
    LibrarySheetPreview(page = 1) {
        LibrarySortPage(
            strip = previewStrip { if (it == 4) SortReason.None else SortReason.Score(9.0 - it * 0.5) },
            choices = animeLibrarySortChoices(hasTracker = true),
            selected = AnimeLibrarySort.Type.TrackerMean,
            descending = true,
            resetEnabled = true,
            onReset = {},
            onSelect = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun LibrarySheetEmptyFilterPreview() {
    LibrarySheetPreview(
        page = 0,
        count = ShownCount(shown = 0, total = 0),
        covers = persistentListOf(),
    )
}

@PreviewLightDark
@Composable
private fun LibrarySheetEmptyDisplayPreview() {
    LibrarySheetPreview(
        page = 2,
        count = ShownCount(shown = 0, total = 0),
        covers = persistentListOf(),
    )
}

@PreviewLightDark
@Composable
private fun LibrarySheetZeroResultsPreview() {
    LibrarySheetPreview(
        page = 0,
        filters = previewFilters(unread = TriState.ENABLED_IS),
        count = ShownCount(shown = 0, total = 48),
    )
}

@PreviewLightDark
@Composable
private fun LibrarySheetEmptySortPreview() {
    LibrarySheetPreview(page = 1, count = ShownCount(shown = 0, total = 0), covers = persistentListOf()) {
        MangaSortPreviewPage(
            strip = emptyList(),
            selected = MangaLibrarySort.Type.Alphabetical,
            descending = false,
            resetEnabled = false,
        )
    }
}

@PreviewLightDark
@Composable
private fun LibrarySheetDisplayPreview() {
    LibrarySheetPreview(page = 2)
}

@PreviewLightDark
@Composable
private fun LibrarySheetDisplayLargeTextPreview() {
    LibrarySheetPreview(page = 2, displayMode = LibraryDisplayMode.List, listSize = 4, fontScale = 1.5f)
}
