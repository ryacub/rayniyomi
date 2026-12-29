package eu.kanade.tachiyomi.ui.browse

import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionsScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionsScreenModel
import eu.kanade.tachiyomi.util.system.LocaleHelper

internal enum class BrowseExtensionKind { UPDATE, ACTION, INSTALLED, AVAILABLE }

internal enum class BrowseExtensionMove { NONE, LEAVING, ENTERING }

internal sealed interface BrowseExtensionRow {
    val media: BrowseMedia
    val name: String
    val pkgName: String
    val lang: String?
    val versionName: String
    val isNsfw: Boolean
    val isUntrusted: Boolean
    val isObsolete: Boolean
    val hasWebView: Boolean
    val isRetryable: Boolean
    val newVersion: String?
    val installStep: InstallStep
    val kind: BrowseExtensionKind
    val move: BrowseExtensionMove

    fun withMove(move: BrowseExtensionMove): BrowseExtensionRow

    val extensionPackage: String
        get() = extensionPackageOf(pkgName)

    val versionLabel: String
        get() = newVersion?.takeIf { it != versionName }?.let { "$versionName → $it" } ?: versionName

    val key: String
        get() = browseMediaKey(media, "${kind.name.lowercase()}-$pkgName")

    data class Anime(
        val item: AnimeExtensionUiModel.Item,
        override val kind: BrowseExtensionKind,
        override val newVersion: String? = null,
        override val move: BrowseExtensionMove = BrowseExtensionMove.NONE,
    ) : BrowseExtensionRow {
        override fun withMove(move: BrowseExtensionMove) = copy(move = move)

        override val media get() = BrowseMedia.ANIME
        override val name get() = item.extension.name
        override val pkgName get() = item.extension.pkgName
        override val lang get() = item.extension.lang
        override val versionName get() = item.extension.versionName
        override val isNsfw get() = item.extension.isNsfw
        override val isUntrusted get() = item.extension is AnimeExtension.Untrusted
        override val isObsolete get() = (item.extension as? AnimeExtension.Installed)?.isObsolete == true
        override val hasWebView get() = (item.extension as? AnimeExtension.Available)?.sources?.isNotEmpty() == true
        override val isRetryable
            get() = when (val extension = item.extension) {
                is AnimeExtension.Available -> true
                is AnimeExtension.Installed -> extension.hasUpdate
                is AnimeExtension.Untrusted -> false
            }
        override val installStep get() = item.installStep
    }

    data class Manga(
        val item: MangaExtensionUiModel.Item,
        override val kind: BrowseExtensionKind,
        override val newVersion: String? = null,
        override val move: BrowseExtensionMove = BrowseExtensionMove.NONE,
    ) : BrowseExtensionRow {
        override fun withMove(move: BrowseExtensionMove) = copy(move = move)

        override val media get() = BrowseMedia.MANGA
        override val name get() = item.extension.name
        override val pkgName get() = item.extension.pkgName
        override val lang get() = item.extension.lang
        override val versionName get() = item.extension.versionName
        override val isNsfw get() = item.extension.isNsfw
        override val isUntrusted get() = item.extension is MangaExtension.Untrusted
        override val isObsolete get() = (item.extension as? MangaExtension.Installed)?.isObsolete == true
        override val hasWebView get() = (item.extension as? MangaExtension.Available)?.sources?.isNotEmpty() == true
        override val isRetryable
            get() = when (val extension = item.extension) {
                is MangaExtension.Available -> true
                is MangaExtension.Installed -> extension.hasUpdate
                is MangaExtension.Untrusted -> false
            }
        override val installStep get() = item.installStep
    }
}

internal data class BrowseExtensionActions(
    val onOpen: (BrowseExtensionRow) -> Unit = {},
    val onLongClick: (BrowseExtensionRow) -> Unit = {},
    val onInstall: (BrowseExtensionRow) -> Unit = {},
    val onUpdate: (BrowseExtensionRow) -> Unit = {},
    val onUpdateAll: () -> Unit = {},
    val onCancel: (BrowseExtensionRow) -> Unit = {},
    val onRetry: (BrowseExtensionRow) -> Unit = {},
    val onDismissError: (BrowseExtensionRow) -> Unit = {},
    val onTrust: (BrowseExtensionRow) -> Unit = {},
    val onUninstall: (BrowseExtensionRow) -> Unit = {},
    val onDetails: (BrowseExtensionRow) -> Unit = {},
    val onWebView: (BrowseExtensionRow) -> Unit = {},
    val onOpenRepos: () -> Unit = {},
    val onRefresh: () -> Unit = {},
)

internal data class BrowseExtensionGroups(
    val updates: List<BrowseExtensionRow>,
    val needsAction: List<BrowseExtensionRow>,
    val installed: List<BrowseExtensionRow>,
    val available: List<Pair<String, List<BrowseExtensionRow>>>,
    val isLoading: Boolean,
    val isRefreshing: Boolean,
) {
    val isEmpty: Boolean
        get() = updates.isEmpty() && needsAction.isEmpty() && installed.isEmpty() && available.isEmpty()
}

private val extensionNameOrder = compareBy<BrowseExtensionRow, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
    .thenBy { it.media }
    .thenBy { it.pkgName }

internal fun browseExtensionGroups(
    anime: AnimeExtensionsScreenModel.State?,
    manga: MangaExtensionsScreenModel.State?,
): BrowseExtensionGroups {
    val merged = mergeBrowseLists(
        BrowseListLoad(anime.browseRows(), anime?.isLoading == true),
        BrowseListLoad(manga.browseRows(), manga?.isLoading == true),
        extensionNameOrder,
    )
    val byKind = merged.rows.groupBy { it.kind }
    return BrowseExtensionGroups(
        updates = byKind[BrowseExtensionKind.UPDATE].orEmpty(),
        needsAction = byKind[BrowseExtensionKind.ACTION].orEmpty(),
        installed = byKind[BrowseExtensionKind.INSTALLED].orEmpty(),
        available = byKind[BrowseExtensionKind.AVAILABLE].orEmpty()
            .groupBy { it.lang.orEmpty() }
            .toSortedMap(LocaleHelper.comparator)
            .toList(),
        isLoading = merged.isLoading,
        isRefreshing = anime?.isRefreshing == true || manga?.isRefreshing == true,
    )
}

private fun AnimeExtensionsScreenModel.State?.browseRows(): List<BrowseExtensionRow> {
    val state = this ?: return emptyList()
    val held = state.heldRows.values.map { held ->
        state.browseRow(AnimeExtensionUiModel.Item(held.extension, held.installStep))
            .withMove(held.phase.browseMove())
    }
    return state.items.values.flatten().map(state::browseRow).withHeldRows(held)
}

private fun MangaExtensionsScreenModel.State?.browseRows(): List<BrowseExtensionRow> {
    val state = this ?: return emptyList()
    val held = state.heldRows.values.map { held ->
        state.browseRow(MangaExtensionUiModel.Item(held.extension, held.installStep))
            .withMove(held.phase.browseMove())
    }
    return state.items.values.flatten().map(state::browseRow).withHeldRows(held)
}

private fun AnimeExtensionsScreenModel.State.browseRow(item: AnimeExtensionUiModel.Item): BrowseExtensionRow {
    val kind = item.extension.browseKind()
    val newVersion = availableVersions[item.extension.pkgName].takeIf { kind == BrowseExtensionKind.UPDATE }
    return BrowseExtensionRow.Anime(item, kind, newVersion)
}

private fun MangaExtensionsScreenModel.State.browseRow(item: MangaExtensionUiModel.Item): BrowseExtensionRow {
    val kind = item.extension.browseKind()
    val newVersion = availableVersions[item.extension.pkgName].takeIf { kind == BrowseExtensionKind.UPDATE }
    return BrowseExtensionRow.Manga(item, kind, newVersion)
}

private fun HeldExtensionPhase.browseMove() =
    if (this == HeldExtensionPhase.Leaving) BrowseExtensionMove.LEAVING else BrowseExtensionMove.NONE

/** A held row stays in its old group. The rows of its result stay hidden until it leaves. */
private fun List<BrowseExtensionRow>.withHeldRows(held: List<BrowseExtensionRow>): List<BrowseExtensionRow> {
    // Before its first step a hold has nothing to show, so an error stays until the ring replaces it.
    val (leaving, staying) = held.filter { it.installStep != InstallStep.Idle }
        .partition { it.move == BrowseExtensionMove.LEAVING }
    if (leaving.isEmpty() && staying.isEmpty()) return this
    val stayingKeys = staying.mapTo(hashSetOf()) { it.key }
    val stayingPackages = staying.mapTo(hashSetOf()) { it.extensionPackage }
    val leavingKeys = leaving.mapTo(hashSetOf()) { it.key }
    val leavingPackages = leaving.mapTo(hashSetOf()) { it.extensionPackage }
    val listed = mapNotNull { row ->
        when {
            row.key in stayingKeys -> null
            row.kind == BrowseExtensionKind.AVAILABLE || row.key in leavingKeys -> row
            row.extensionPackage in stayingPackages -> null
            row.extensionPackage in leavingPackages -> row.withMove(BrowseExtensionMove.ENTERING)
            else -> row
        }
    }
    val listedKeys = listed.mapTo(hashSetOf()) { it.key }
    return listed + staying + leaving.filter { it.key !in listedKeys }
}

private fun AnimeExtension.browseKind(): BrowseExtensionKind = when (this) {
    is AnimeExtension.Available -> BrowseExtensionKind.AVAILABLE
    is AnimeExtension.Untrusted -> BrowseExtensionKind.ACTION
    is AnimeExtension.Installed -> installedKind(hasUpdate, isObsolete)
}

private fun MangaExtension.browseKind(): BrowseExtensionKind = when (this) {
    is MangaExtension.Available -> BrowseExtensionKind.AVAILABLE
    is MangaExtension.Untrusted -> BrowseExtensionKind.ACTION
    is MangaExtension.Installed -> installedKind(hasUpdate, isObsolete)
}

private fun installedKind(hasUpdate: Boolean, isObsolete: Boolean) = when {
    hasUpdate -> BrowseExtensionKind.UPDATE
    isObsolete -> BrowseExtensionKind.ACTION
    else -> BrowseExtensionKind.INSTALLED
}

internal fun updateAllExtensions(
    media: BrowseMedia,
    anime: AnimeExtensionsScreenModel,
    manga: MangaExtensionsScreenModel,
) {
    if (media != BrowseMedia.MANGA) anime.updateAllExtensions()
    if (media != BrowseMedia.ANIME) manga.updateAllExtensions()
}

internal fun refreshExtensions(
    media: BrowseMedia,
    anime: AnimeExtensionsScreenModel,
    manga: MangaExtensionsScreenModel,
) {
    if (media != BrowseMedia.MANGA) anime.findAvailableExtensions()
    if (media != BrowseMedia.ANIME) manga.findAvailableExtensions()
}

internal fun extensionRepoCountFor(media: BrowseMedia, animeRepos: Int, mangaRepos: Int): Int = when (media) {
    BrowseMedia.ANIME -> animeRepos
    BrowseMedia.MANGA -> mangaRepos
    else -> animeRepos + mangaRepos
}

internal fun BrowseScreenModel.State.extensionQueryFor(model: BrowseMedia): String? {
    val shown = shownMedia(BrowseSection.EXTENSIONS)
    val covered = shown == BrowseMedia.ALL || shown == model
    return queryFor(BrowseSection.EXTENSIONS, if (covered) shown else model)
}
