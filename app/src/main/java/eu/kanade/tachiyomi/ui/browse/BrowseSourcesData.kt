package eu.kanade.tachiyomi.ui.browse

import eu.kanade.presentation.browse.anime.AnimeSourceUiModel
import eu.kanade.presentation.browse.manga.MangaSourceUiModel
import eu.kanade.tachiyomi.ui.browse.anime.source.AnimeSourcesScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.source.MangaSourcesScreenModel
import tachiyomi.domain.source.anime.model.AnimeSource
import tachiyomi.domain.source.manga.model.Source
import tachiyomi.source.local.entries.anime.LocalAnimeSource
import tachiyomi.source.local.entries.manga.LocalMangaSource
import tachiyomi.domain.source.anime.model.Pin as AnimePin
import tachiyomi.domain.source.manga.model.Pin as MangaPin

internal data class BrowseListLoad<T>(
    val rows: List<T>,
    val isLoading: Boolean,
    val hasError: Boolean,
)

internal fun <T> mergeBrowseLists(
    anime: BrowseListLoad<T>,
    manga: BrowseListLoad<T>,
    order: Comparator<T>,
): BrowseListLoad<T> = BrowseListLoad(
    rows = (anime.rows + manga.rows).sortedWith(order),
    isLoading = anime.isLoading || manga.isLoading,
    hasError = anime.hasError || manga.hasError,
)

internal sealed interface BrowseSourceRow {
    val id: Long
    val name: String
    val language: String
    val media: BrowseMedia
    val isLocal: Boolean
    val isPinned: Boolean
    val supportsLatest: Boolean

    val key: String
        get() = "$media-$id"

    data class Anime(val source: AnimeSource) : BrowseSourceRow {
        override val id get() = source.id
        override val name get() = source.name
        override val language get() = source.lang
        override val media get() = BrowseMedia.ANIME
        override val isLocal get() = id == LocalAnimeSource.ID
        override val isPinned get() = AnimePin.Pinned in source.pin
        override val supportsLatest get() = source.supportsLatest
    }

    data class Manga(val source: Source) : BrowseSourceRow {
        override val id get() = source.id
        override val name get() = source.name
        override val language get() = source.lang
        override val media get() = BrowseMedia.MANGA
        override val isLocal get() = id == LocalMangaSource.ID
        override val isPinned get() = MangaPin.Pinned in source.pin
        override val supportsLatest get() = source.supportsLatest
    }
}

internal val sourceNameOrder = compareBy<BrowseSourceRow, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
    .thenBy { it.media }
    .thenBy { it.id }

internal data class BrowseMediaSources(
    val list: BrowseListLoad<BrowseSourceRow>,
    val lastUsed: BrowseSourceRow?,
)

internal fun AnimeSourcesScreenModel.State.browseSources(): BrowseMediaSources {
    val sources = items.filterIsInstance<AnimeSourceUiModel.Item>().map { it.source }
    val lastUsedId = sources.firstOrNull { it.isUsedLast }?.id
    val rows = sources.filterNot { it.isUsedLast }.map { BrowseSourceRow.Anime(it) }
    return BrowseMediaSources(
        list = BrowseListLoad(rows.sortedWith(sourceNameOrder), isLoading, hasLoadError),
        lastUsed = rows.firstOrNull { it.id == lastUsedId },
    )
}

internal fun MangaSourcesScreenModel.State.browseSources(): BrowseMediaSources {
    val sources = items.filterIsInstance<MangaSourceUiModel.Item>().map { it.source }
    val lastUsedId = sources.firstOrNull { it.isUsedLast }?.id
    val rows = sources.filterNot { it.isUsedLast }.map { BrowseSourceRow.Manga(it) }
    return BrowseMediaSources(
        list = BrowseListLoad(rows.sortedWith(sourceNameOrder), isLoading, hasLoadError),
        lastUsed = rows.firstOrNull { it.id == lastUsedId },
    )
}

internal fun latestBrowseSource(
    anime: BrowseSourceRow?,
    animeTime: Long,
    manga: BrowseSourceRow?,
    mangaTime: Long,
): BrowseSourceRow? = when {
    anime == null -> manga
    manga == null -> anime
    mangaTime > animeTime -> manga
    else -> anime
}

internal enum class SourceGroupType { PINNED, MULTI, LANGUAGE, LOCAL, UNSPECIFIED }

internal data class SourceGroup(val type: SourceGroupType, val language: String = "")

internal fun groupBrowseSources(
    rows: List<BrowseSourceRow>,
    query: String,
    languageName: (String) -> String,
): Map<SourceGroup, List<BrowseSourceRow>> {
    return rows.filter { it.name.contains(query, ignoreCase = true) }
        .groupBy {
            when {
                it.isPinned -> SourceGroup(SourceGroupType.PINNED)
                it.isLocal -> SourceGroup(SourceGroupType.LOCAL)
                it.language == "all" -> SourceGroup(SourceGroupType.MULTI, it.language)
                it.language.isBlank() -> SourceGroup(SourceGroupType.UNSPECIFIED)
                else -> SourceGroup(SourceGroupType.LANGUAGE, it.language)
            }
        }
        .toSortedMap(
            compareBy<SourceGroup> { it.type }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { languageName(it.language) }
                .thenBy { it.language },
        )
}
