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
    val categoryId: Long
    val sortTitle: String
    val lastViewed: Long
    val unviewedCount: Long
    val totalCount: Long
    val latestUpload: Long
    val fetchedAt: Long
    val lastUpdate: Long
    val dateAdded: Long
    val isSeasonParent: Boolean

    val key: String get() = allLibraryKey(media, id)

    data class Anime(val item: AnimeLibraryItem) : AllLibraryItem {
        private val library get() = item.libraryAnime
        override val media get() = LibraryMedia.ANIME
        override val id get() = library.id
        override val categoryId get() = library.category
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
        override val categoryId get() = library.category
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

fun allLibraryKey(media: LibraryMedia, id: Long): String = "${media.name}:$id"

const val ALL_DEFAULT_CATEGORY_KEY = ""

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
    val result = mutableListOf<AllCategory>()

    val animeDefault = animeCategories.firstOrNull { it.isSystemCategory }
    val mangaDefault = mangaCategories.firstOrNull { it.isSystemCategory }
    val animeUncategorized = animeItemsByCategoryId[Category.UNCATEGORIZED_ID].orEmpty().isNotEmpty()
    val mangaUncategorized = mangaItemsByCategoryId[Category.UNCATEGORIZED_ID].orEmpty().isNotEmpty()
    val hasUncategorized = animeUncategorized || mangaUncategorized
    val libraryEmpty = animeItemsByCategoryId.isEmpty() && mangaItemsByCategoryId.isEmpty()
    val defaultSource = animeDefault ?: mangaDefault
    if (defaultSource != null && (hasUncategorized || libraryEmpty)) {
        result += AllCategory(
            key = ALL_DEFAULT_CATEGORY_KEY,
            name = defaultSource.name,
            animeCategoryId = animeDefault?.id.takeIf { libraryEmpty || animeUncategorized },
            mangaCategoryId = mangaDefault?.id.takeIf { libraryEmpty || mangaUncategorized },
        )
    }

    val animeNamed = namedCategories(animeCategories)
    val mangaNamed = namedCategories(mangaCategories).toMap()
    val usedByAnime = animeNamed.map { it.first }.toSet()

    animeNamed.forEach { (name, category) ->
        result += AllCategory(
            key = name,
            name = name,
            animeCategoryId = category.id,
            mangaCategoryId = mangaNamed[name]?.id,
        )
    }
    mangaNamed.forEach { (name, category) ->
        if (name !in usedByAnime) {
            result += AllCategory(
                key = name,
                name = name,
                animeCategoryId = null,
                mangaCategoryId = category.id,
            )
        }
    }
    return result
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
    return categories.indexOfFirst { it.key == savedKey }.coerceAtLeast(0)
}

const val CONTINUE_ROW_LIMIT = 5

fun continueRow(items: List<AllLibraryItem>, query: String?, selectionMode: Boolean): List<AllLibraryItem> {
    if (selectionMode || !query.isNullOrEmpty()) return emptyList()
    return items.take(CONTINUE_ROW_LIMIT)
}

suspend fun continueItemsWithNext(
    items: List<AllLibraryItem>,
    nextItemAvailable: suspend (AllLibraryItem) -> Boolean,
): List<AllLibraryItem> {
    val result = mutableListOf<AllLibraryItem>()
    for (candidate in continueCandidates(items)) {
        if (result.size >= CONTINUE_ROW_LIMIT) break
        if (nextItemAvailable(candidate)) result += candidate
    }
    return result
}

data class ContinuePick<I : AllLibraryItem, T : Any>(val item: I, val next: T)

suspend fun <I : AllLibraryItem, T : Any> firstContinueWithNext(
    items: List<I>,
    nextItem: suspend (I) -> T?,
): ContinuePick<I, T>? {
    for (candidate in continueCandidates(items)) {
        val next = nextItem(candidate)
        if (next != null) return ContinuePick(candidate, next)
    }
    return null
}

fun <I : AllLibraryItem> continueCandidates(items: List<I>): List<I> {
    return items
        .distinctBy { it.key }
        .filter { it.lastViewed > 0 && it.unviewedCount > 0 && !it.isSeasonParent }
        .sortedByDescending { it.lastViewed }
}

data class CatalogHeader(val categoryName: String?, val count: Int?)

fun catalogHeader(
    tabsVisible: Boolean,
    showCount: Boolean,
    libraryCount: Int,
    categoryName: String,
    categoryCount: Int,
): CatalogHeader {
    return if (tabsVisible) {
        CatalogHeader(categoryName = null, count = libraryCount.takeIf { showCount })
    } else {
        CatalogHeader(categoryName = categoryName, count = categoryCount.takeIf { showCount })
    }
}

enum class AllLibrarySortType(val labelRes: StringResource, val shortLabelRes: StringResource) {
    ALPHABETICAL(AYMR.strings.all_sort_alphabetically, AYMR.strings.all_sort_short_alphabetical),
    TOTAL(AYMR.strings.all_sort_total, AYMR.strings.all_sort_short_total),
    LAST_VIEWED(AYMR.strings.all_sort_last_viewed, AYMR.strings.all_sort_last_viewed),
    LAST_UPDATE(AYMR.strings.all_sort_last_update, AYMR.strings.all_sort_short_last_update),
    UNVIEWED(AYMR.strings.all_sort_unviewed, AYMR.strings.all_filter_unviewed),
    LATEST(AYMR.strings.all_sort_latest, AYMR.strings.all_sort_short_latest),
    FETCH_DATE(AYMR.strings.all_sort_fetch_date, AYMR.strings.all_sort_fetch_date),
    DATE_ADDED(AYMR.strings.all_sort_date_added, AYMR.strings.all_sort_date_added),
    TRACKER(AYMR.strings.all_sort_tracker, AYMR.strings.all_sort_short_tracker),
    RANDOM(AYMR.strings.all_sort_random, AYMR.strings.all_sort_random),
    ;

    fun toAnimeType(): AnimeLibrarySort.Type = when (this) {
        ALPHABETICAL -> AnimeLibrarySort.Type.Alphabetical
        TOTAL -> AnimeLibrarySort.Type.TotalEpisodes
        LAST_VIEWED -> AnimeLibrarySort.Type.LastSeen
        LAST_UPDATE -> AnimeLibrarySort.Type.LastUpdate
        UNVIEWED -> AnimeLibrarySort.Type.UnseenCount
        LATEST -> AnimeLibrarySort.Type.LatestEpisode
        FETCH_DATE -> AnimeLibrarySort.Type.EpisodeFetchDate
        DATE_ADDED -> AnimeLibrarySort.Type.DateAdded
        TRACKER -> AnimeLibrarySort.Type.TrackerMean
        RANDOM -> AnimeLibrarySort.Type.Random
    }

    fun toMangaType(): MangaLibrarySort.Type = when (this) {
        ALPHABETICAL -> MangaLibrarySort.Type.Alphabetical
        TOTAL -> MangaLibrarySort.Type.TotalChapters
        LAST_VIEWED -> MangaLibrarySort.Type.LastRead
        LAST_UPDATE -> MangaLibrarySort.Type.LastUpdate
        UNVIEWED -> MangaLibrarySort.Type.UnreadCount
        LATEST -> MangaLibrarySort.Type.LatestChapter
        FETCH_DATE -> MangaLibrarySort.Type.ChapterFetchDate
        DATE_ADDED -> MangaLibrarySort.Type.DateAdded
        TRACKER -> MangaLibrarySort.Type.TrackerMean
        RANDOM -> MangaLibrarySort.Type.Random
    }

    companion object {
        fun fromAnimeType(type: AnimeLibrarySort.Type): AllLibrarySortType? = entries.firstOrNull {
            it.toAnimeType() == type
        }

        fun fromMangaType(type: MangaLibrarySort.Type): AllLibrarySortType? = entries.firstOrNull {
            it.toMangaType() == type
        }
    }
}

data class AllLibrarySort(val type: AllLibrarySortType, val isAscending: Boolean) {
    companion object {
        val default = AllLibrarySort(AllLibrarySortType.ALPHABETICAL, isAscending = true)

        fun serialize(sort: AllLibrarySort): String = "${sort.type.name},${sort.isAscending}"

        fun deserialize(serialized: String): AllLibrarySort {
            val type = AllLibrarySortType.entries.firstOrNull { it.name == serialized.substringBefore(',') }
            val ascending = serialized.substringAfter(',', "").toBooleanStrictOrNull()
            return if (type == null || ascending == null) default else AllLibrarySort(type, ascending)
        }
    }
}

const val DEFAULT_TRACKER_SCORE = -1.0

fun sortAllItems(
    items: List<AllLibraryItem>,
    sort: AllLibrarySort,
    trackerScores: Map<String, Double>,
    randomSeed: Int,
): List<AllLibraryItem> {
    if (sort.type == AllLibrarySortType.RANDOM) return items.shuffled(Random(randomSeed))

    val alphabetical = Comparator<AllLibraryItem> { a, b -> a.sortTitle.compareToWithCollator(b.sortTitle) }
    val primary: Comparator<AllLibraryItem> = when (sort.type) {
        AllLibrarySortType.ALPHABETICAL -> alphabetical
        AllLibrarySortType.TOTAL -> compareBy { it.totalCount }
        AllLibrarySortType.LAST_VIEWED -> compareBy { it.lastViewed }
        AllLibrarySortType.LAST_UPDATE -> compareBy { it.lastUpdate }
        AllLibrarySortType.UNVIEWED -> Comparator { a, b ->
            when {
                a.unviewedCount == b.unviewedCount -> 0
                a.unviewedCount == 0L -> if (sort.isAscending) 1 else -1
                b.unviewedCount == 0L -> if (sort.isAscending) -1 else 1
                else -> a.unviewedCount.compareTo(b.unviewedCount)
            }
        }
        AllLibrarySortType.LATEST -> compareBy { it.latestUpload }
        AllLibrarySortType.FETCH_DATE -> compareBy { it.fetchedAt }
        AllLibrarySortType.DATE_ADDED -> compareBy { it.dateAdded }
        AllLibrarySortType.TRACKER -> compareBy { trackerScores[it.key] ?: DEFAULT_TRACKER_SCORE }
        AllLibrarySortType.RANDOM -> alphabetical
    }
    val directed = if (sort.isAscending) primary else primary.reversed()
    return items.sortedWith(directed.then(alphabetical))
}

internal fun sumProgress(anime: LibraryUpdateProgress?, manga: LibraryUpdateProgress?): LibraryUpdateProgress? {
    if (anime == null) return manga
    if (manga == null) return anime
    return LibraryUpdateProgress(
        activeTitles = anime.activeTitles + manga.activeTitles,
        completed = anime.completed + manga.completed,
        total = anime.total + manga.total,
    )
}

enum class UpdateSnackbar { UPDATING_LIBRARY, UPDATING_CATEGORY, ALREADY_RUNNING }

fun updateSnackbar(animeStarted: Boolean?, mangaStarted: Boolean?, isCategory: Boolean): UpdateSnackbar {
    return when {
        animeStarted != true && mangaStarted != true -> UpdateSnackbar.ALREADY_RUNNING
        isCategory -> UpdateSnackbar.UPDATING_CATEGORY
        else -> UpdateSnackbar.UPDATING_LIBRARY
    }
}

data class UpdateTarget(val categoryId: Long?)

data class UpdateTargets(val anime: UpdateTarget?, val manga: UpdateTarget?)

fun updateTargets(category: AllCategory?): UpdateTargets {
    if (category == null) return UpdateTargets(UpdateTarget(null), UpdateTarget(null))
    return UpdateTargets(
        anime = category.animeCategoryId?.let(::UpdateTarget),
        manga = category.mangaCategoryId?.let(::UpdateTarget),
    )
}

enum class SelectionKind { MIXED, ANIME_ONLY, MANGA_ONLY }

fun selectionKind(selection: List<AllLibraryItem>): SelectionKind {
    val medias = selection.map { it.media }.toSet()
    return when (medias) {
        setOf(LibraryMedia.ANIME) -> SelectionKind.ANIME_ONLY
        setOf(LibraryMedia.MANGA) -> SelectionKind.MANGA_ONLY
        else -> SelectionKind.MIXED
    }
}

val SelectionKind.canSetCategories: Boolean get() = this != SelectionKind.MIXED

fun randomEntry(items: List<AllLibraryItem>, random: Random): AllLibraryItem? = items.randomOrNull(random)
