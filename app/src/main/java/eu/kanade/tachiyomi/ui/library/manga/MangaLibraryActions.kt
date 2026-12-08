package eu.kanade.tachiyomi.ui.library.manga

import dev.zacsweers.metro.Inject
import eu.kanade.core.util.fastFilterNot
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.items.chapter.interactor.SetReadStatus
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.util.chapter.getNextUnread
import eu.kanade.tachiyomi.util.removeCovers
import tachiyomi.domain.category.manga.interactor.GetVisibleMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.history.manga.interactor.GetNextChapters
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.source.manga.service.MangaSourceManager

@Inject
class MangaLibraryActions(
    private val getCategories: GetVisibleMangaCategories,
    private val getNextChapters: GetNextChapters,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val setReadStatus: SetReadStatus,
    private val updateManga: UpdateManga,
    private val setMangaCategories: SetMangaCategories,
    private val coverCache: MangaCoverCache,
    private val sourceManager: MangaSourceManager,
    private val downloadManager: MangaDownloadManager,
) {

    suspend fun getNextUnreadChapter(manga: Manga): Chapter? {
        return getChaptersByMangaId.await(manga.id, applyScanlatorFilter = true).getNextUnread(manga, downloadManager)
    }

    suspend fun getCommonCategories(mangas: List<Manga>): Collection<Category> {
        if (mangas.isEmpty()) return emptyList()
        return mangas
            .map { getCategories.await(it.id).toSet() }
            .reduce { set1, set2 -> set1.intersect(set2) }
    }

    suspend fun getMixCategories(mangas: List<Manga>): Collection<Category> {
        if (mangas.isEmpty()) return emptyList()
        val mangaCategories = mangas.map { getCategories.await(it.id).toSet() }
        val common = mangaCategories.reduce { set1, set2 -> set1.intersect(set2) }
        return mangaCategories.flatten().distinct().subtract(common)
    }

    /**
     * Queues the amount specified of unread chapters from the list of mangas given.
     *
     * @param amount the amount to queue or null to queue all
     */
    suspend fun downloadUnreadChapters(mangas: List<Manga>, amount: Int?) {
        mangas.forEach { manga ->
            val chapters = getNextChapters.await(manga.id)
                .fastFilterNot { chapter ->
                    downloadManager.getQueuedDownloadOrNull(chapter.id) != null ||
                        downloadManager.isChapterDownloaded(
                            chapter.name,
                            chapter.scanlator,
                            manga.title,
                            manga.source,
                        )
                }
                .let { if (amount != null) it.take(amount) else it }

            downloadManager.downloadChapters(manga, chapters)
        }
    }

    suspend fun markRead(mangas: List<Manga>, read: Boolean) {
        mangas.forEach { manga ->
            setReadStatus.await(
                manga = manga,
                read = read,
            )
        }
    }

    suspend fun removeMangas(mangaList: List<Manga>, deleteFromLibrary: Boolean, deleteChapters: Boolean) {
        val mangaToDelete = mangaList.distinctBy { it.id }

        if (deleteFromLibrary) {
            val toDelete = mangaToDelete.map {
                it.removeCovers(coverCache)
                MangaUpdate(
                    favorite = false,
                    id = it.id,
                )
            }
            updateManga.awaitAll(toDelete)
        }

        if (deleteChapters) {
            mangaToDelete.forEach { manga ->
                val source = sourceManager.get(manga.source) as? HttpSource
                if (source != null) {
                    downloadManager.deleteManga(manga, source)
                }
            }
        }
    }

    suspend fun setCategories(
        mangaList: List<Manga>,
        addCategories: List<Long>,
        removeCategories: List<Long>,
    ) {
        mangaList.forEach { manga ->
            val categoryIds = getCategories.await(manga.id)
                .map { it.id }
                .subtract(removeCategories.toSet())
                .plus(addCategories)
                .toList()

            setMangaCategories.await(manga.id, categoryIds)
        }
    }
}
