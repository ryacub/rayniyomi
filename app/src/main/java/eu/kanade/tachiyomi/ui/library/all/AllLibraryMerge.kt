package eu.kanade.tachiyomi.ui.library.all

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.data.library.LibraryUpdateProgress
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import tachiyomi.core.common.util.lang.compareToWithCollator
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.model.flattenForDisplay
import tachiyomi.domain.category.model.prefixedDisplayName
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.i18n.aniyomi.AYMR
import kotlin.random.Random

sealed interface AllLibraryItem {
    val media: LibraryMedia
    val id: Long
    val sortTitle: String
    val lastViewed: Long
    val unviewedCount: Long
    val totalCount: Long
    val latestUpload: Long
    val fetchedAt: Long
    val lastUpdate: Long
    val dateAdded: Long
    val isSeasonParent: Boolean

    val key: String get() = "${media.name}:$id"

    data class Anime(val item: AnimeLibraryItem) : AllLibraryItem {
        private val library get() = item.libraryAnime
        override val media get() = LibraryMedia.ANIME
        override val id get() = library.id
        override val sortTitle get() = item.sortTitle
        override val lastViewed get() = library.lastSeen
        override val unviewedCount get() = library.unseenCount
        override val totalCount get() = library.totalCount
        override val latestUpload get() = library.latestUpload
        override val fetchedAt get() = library.episodeFetchedAt
        override val lastUpdate get() = library.anime.lastUpdate
        override val dateAdded get() = library.anime.dateAdded
        override val isSeasonParent get() = library.anime.fetchType == FetchType.Seasons
    }

    data class Manga(val item: MangaLibraryItem) : AllLibraryItem {
        private val library get() = item.libraryManga
        override val media get() = LibraryMedia.MANGA
        override val id get() = library.id
        override val sortTitle get() = item.sortTitle
        override val lastViewed get() = library.lastRead
        override val unviewedCount get() = library.unreadCount
        override val totalCount get() = library.totalChapters
        override val latestUpload get() = library.latestUpload
        override val fetchedAt get() = library.chapterFetchedAt
        override val lastUpdate get() = library.manga.lastUpdate
        override val dateAdded get() = library.manga.dateAdded
        override val isSeasonParent get() = false
    }
}

const val ALL_DEFAULT_CATEGORY_KEY = "\u0000default"

data class AllCategory(
    val key: String,
    val name: String,
    val animeCategoryId: Long?,
    val mangaCategoryId: Long?,
)

fun mergeAllCategories(
    animeCategories: List<Category>,
    mangaCategories: List<Category>,
    animeItemsByCategoryId: Map<Long, List<AllLibraryItem>>,
    mangaItemsByCategoryId: Map<Long, List<AllLibraryItem>>,
): List<AllCategory> {
    return emptyList()
}

private fun namedCategories(categories: List<Category>): List<Pair<String, Category>> {
    val byId = categories.associateBy(Category::id)
    return categories
        .filterNot { it.isSystemCategory }
        .flattenForDisplay()
        .map { it.prefixedDisplayName(byId) to it }
        .distinctBy { it.first }
}

fun allCategoryIndexFor(savedKey: String?, categories: List<AllCategory>): Int {
    return -1
}

const val CONTINUE_ROW_LIMIT = 5

fun continueRow(
    items: List<AllLibraryItem>,
    query: String?,
    selectionMode: Boolean,
    nextItemAvailable: (AllLibraryItem) -> Boolean,
): List<AllLibraryItem> {
    return emptyList()
}

data class CatalogHeader(val categoryName: String?, val count: Int?)

fun catalogHeader(
    tabsVisible: Boolean,
    showCount: Boolean,
    libraryCount: Int,
    categoryName: String,
    categoryCount: Int,
): CatalogHeader {
    return CatalogHeader(null, null)
}

enum class AllLibrarySortType(val labelRes: StringResource) {
    ALPHABETICAL(AYMR.strings.all_sort_alphabetically),
    TOTAL(AYMR.strings.all_sort_total),
    LAST_VIEWED(AYMR.strings.all_sort_last_viewed),
    LAST_UPDATE(AYMR.strings.all_sort_last_update),
    UNVIEWED(AYMR.strings.all_sort_unviewed),
    LATEST(AYMR.strings.all_sort_latest),
    FETCH_DATE(AYMR.strings.all_sort_fetch_date),
    DATE_ADDED(AYMR.strings.all_sort_date_added),
    TRACKER(AYMR.strings.all_sort_tracker),
    RANDOM(AYMR.strings.all_sort_random),
    ;

    fun toAnimeType(): AnimeLibrarySort.Type {
        return AnimeLibrarySort.Type.Alphabetical
    }

    fun toMangaType(): MangaLibrarySort.Type {
        return MangaLibrarySort.Type.Alphabetical
    }

    companion object {
        fun fromAnimeType(type: AnimeLibrarySort.Type): AllLibrarySortType? {
            return null
        }

        fun fromMangaType(type: MangaLibrarySort.Type): AllLibrarySortType? {
            return null
        }
    }
}

data class AllLibrarySort(val type: AllLibrarySortType, val isAscending: Boolean)

const val DEFAULT_TRACKER_SCORE = -1.0

fun sortAllItems(
    items: List<AllLibraryItem>,
    sort: AllLibrarySort,
    trackerScores: Map<String, Double>,
    randomSeed: Int,
): List<AllLibraryItem> {
    return items
}

internal fun sumProgress(anime: LibraryUpdateProgress?, manga: LibraryUpdateProgress?): LibraryUpdateProgress? {
    return null
}

enum class UpdateSnackbar { UPDATING_LIBRARY, UPDATING_CATEGORY, ALREADY_RUNNING }

fun updateSnackbar(animeStarted: Boolean?, mangaStarted: Boolean?, isCategory: Boolean): UpdateSnackbar {
    return UpdateSnackbar.ALREADY_RUNNING
}

data class UpdateTarget(val categoryId: Long?)

data class UpdateTargets(val anime: UpdateTarget?, val manga: UpdateTarget?)

fun updateTargets(category: AllCategory?): UpdateTargets {
    return UpdateTargets(null, null)
}

enum class SelectionKind { MIXED, ANIME_ONLY, MANGA_ONLY }

fun selectionKind(selection: List<AllLibraryItem>): SelectionKind {
    return SelectionKind.MIXED
}

val SelectionKind.canSetCategories: Boolean get() = false

fun randomEntry(items: List<AllLibraryItem>, random: Random): AllLibraryItem? {
    return null
}
