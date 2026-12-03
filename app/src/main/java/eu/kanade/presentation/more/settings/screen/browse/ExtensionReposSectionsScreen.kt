package eu.kanade.presentation.more.settings.screen.browse

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import tachiyomi.i18n.aniyomi.AYMR

class ExtensionReposSectionsScreen(
    private val media: BrowseMedia,
    private val url: String? = null,
) : Screen() {

    @Composable
    override fun Content() {
        val animeModel = assistedMetroViewModel<ExtensionReposScreenModel, ExtensionReposScreenModel.Factory>(
            key = ANIME_KEY,
        ) {
            create(
                AnimeExtensionRepoDependencies(
                    getExtensionRepo = appGraph.getAnimeExtensionRepo,
                    createExtensionRepo = appGraph.createAnimeExtensionRepo,
                    deleteExtensionRepo = appGraph.deleteAnimeExtensionRepo,
                    replaceExtensionRepo = appGraph.replaceAnimeExtensionRepo,
                    updateExtensionRepo = appGraph.updateAnimeExtensionRepo,
                ),
            )
        }
        val mangaModel = assistedMetroViewModel<ExtensionReposScreenModel, ExtensionReposScreenModel.Factory>(
            key = MANGA_KEY,
        ) {
            create(
                MangaExtensionRepoDependencies(
                    getExtensionRepo = appGraph.getMangaExtensionRepo,
                    createExtensionRepo = appGraph.createMangaExtensionRepo,
                    deleteExtensionRepo = appGraph.deleteMangaExtensionRepo,
                    replaceExtensionRepo = appGraph.replaceMangaExtensionRepo,
                    updateExtensionRepo = appGraph.updateMangaExtensionRepo,
                ),
            )
        }
        ExtensionReposSectionsContent(
            media = media,
            url = url,
            animeModel = animeModel,
            mangaModel = mangaModel,
        )
    }

    private companion object {
        const val ANIME_KEY = "anime-repos"
        const val MANGA_KEY = "manga-repos"
    }
}

internal sealed interface AddRepoOutcome {
    data object Close : AddRepoOutcome
    data class ShowError(val stringRes: StringResource) : AddRepoOutcome
}

internal fun addRepoOutcome(event: RepoEvent): AddRepoOutcome = when (event) {
    RepoEvent.Created -> AddRepoOutcome.Close
    is RepoEvent.LocalizedMessage -> AddRepoOutcome.ShowError(event.stringRes)
    RepoEvent.CreateFailed -> AddRepoOutcome.ShowError(AYMR.strings.browse_repo_create_failed)
}

internal fun addRepoMedia(scheme: String?, type: String?): BrowseMedia = when (scheme) {
    "aniyomi" -> BrowseMedia.ANIME
    "rayniyomi" -> if (type.equals("anime", ignoreCase = true)) BrowseMedia.ANIME else BrowseMedia.MANGA
    else -> BrowseMedia.MANGA
}

internal fun reposSectionsFor(media: BrowseMedia): List<BrowseMedia> = when (media) {
    BrowseMedia.ANIME -> listOf(BrowseMedia.ANIME)
    BrowseMedia.MANGA -> listOf(BrowseMedia.MANGA)
    else -> listOf(BrowseMedia.ANIME, BrowseMedia.MANGA)
}

internal fun addRepoDefaultMedia(media: BrowseMedia): BrowseMedia {
    return if (media == BrowseMedia.ANIME) BrowseMedia.ANIME else BrowseMedia.MANGA
}

internal fun extensionReposScreen(media: BrowseMedia, url: String? = null, newUi: Boolean): Screen = when {
    newUi -> ExtensionReposSectionsScreen(media, url)
    media == BrowseMedia.ANIME -> AnimeExtensionReposScreen(url)
    else -> MangaExtensionReposScreen(url)
}

private val addRepoSchemes = setOf("aniyomi", "tachiyomi", "rayniyomi")

internal fun isAddRepoLink(scheme: String?, host: String?): Boolean = scheme in addRepoSchemes && host == "add-repo"
