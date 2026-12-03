package eu.kanade.tachiyomi.ui.browse

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.BrowseExtensionsContent
import eu.kanade.presentation.browse.manga.ExtensionTrustDialog
import eu.kanade.presentation.browse.manga.ExtensionUninstallConfirmation
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.more.settings.screen.browse.ExtensionReposSectionsScreen
import eu.kanade.presentation.util.rememberRequestPackageInstallsPermissionState
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionFilterScreen
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionsScreenModel
import eu.kanade.tachiyomi.ui.browse.anime.extension.details.AnimeExtensionDetailsScreen
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionFilterScreen
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionsScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.details.MangaExtensionDetailsScreen
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import eu.kanade.tachiyomi.util.system.isPackageInstalled
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun redesignedExtensionsTab(
    media: BrowseMedia,
    query: String,
    animeModel: AnimeExtensionsScreenModel,
    mangaModel: MangaExtensionsScreenModel,
): TabContent {
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current
    val graph = appGraph
    val animeState by animeModel.state.collectAsStateWithLifecycle()
    val mangaState by mangaModel.state.collectAsStateWithLifecycle()
    val animeRepos by remember { graph.getAnimeExtensionRepoCount.subscribe() }.collectAsStateWithLifecycle(0)
    val mangaRepos by remember { graph.getMangaExtensionRepoCount.subscribe() }.collectAsStateWithLifecycle(0)
    val installGranted = rememberRequestPackageInstallsPermissionState(initialValue = true)
    val groups = remember(media, animeState, mangaState) {
        browseExtensionGroups(
            anime = animeState.takeIf { media != BrowseMedia.MANGA },
            manga = mangaState.takeIf { media != BrowseMedia.ANIME },
        )
    }
    val operations = remember(animeModel, mangaModel) { ExtensionRowOperations(animeModel, mangaModel) }
    val filter = stringResource(MR.strings.action_filter)
    val repos = stringResource(MR.strings.label_extension_repos)

    return TabContent(
        titleRes = MR.strings.label_extensions,
        actions = persistentListOf(
            AppBar.Action(
                title = filter,
                icon = Icons.Outlined.FilterList,
                onClick = { navigator.push(extensionFilterScreen(media)) },
            ),
            AppBar.OverflowAction(title = repos, onClick = { navigator.push(ExtensionReposSectionsScreen(media)) }),
        ),
        content = { padding, _ ->
            var trustKey by rememberSaveable { mutableStateOf<String?>(null) }
            var removalKey by rememberSaveable { mutableStateOf<String?>(null) }
            val rows = groups.updates + groups.needsAction + groups.installed
            val trustRow = rows.firstOrNull { it.key == trustKey }
            val removalRow = rows.firstOrNull { it.key == removalKey }

            fun uninstall(row: BrowseExtensionRow) {
                if (context.isPackageInstalled(row.pkgName)) operations.uninstall(row) else removalKey = row.key
            }

            BrowseExtensionsContent(
                media = media,
                groups = groups,
                query = query,
                showPermissionBanner = !installGranted &&
                    (animeState.installer ?: mangaState.installer)?.requiresSystemPermission == true,
                repoCount = extensionRepoCountFor(media, animeRepos, mangaRepos),
                noRepos = hasNoReposFor(media, animeRepos, mangaRepos),
                contentPadding = padding,
                actions = BrowseExtensionActions(
                    onOpen = { row ->
                        when {
                            row.kind == BrowseExtensionKind.AVAILABLE -> operations.install(row)
                            row.isUntrusted -> trustKey = row.key
                            else -> navigator.push(extensionDetailsScreen(row))
                        }
                    },
                    onLongClick = { row ->
                        if (row.kind == BrowseExtensionKind.AVAILABLE) operations.install(row) else uninstall(row)
                    },
                    onInstall = operations::install,
                    onUpdate = operations::update,
                    onUpdateAll = { updateAllExtensions(media, animeModel, mangaModel) },
                    onCancel = operations::cancel,
                    onRetry = operations::retry,
                    onDismissError = operations::dismissError,
                    onTrust = { trustKey = it.key },
                    onUninstall = ::uninstall,
                    onDetails = { navigator.push(extensionDetailsScreen(it)) },
                    onWebView = { row -> extensionWebView(row)?.let(navigator::push) },
                    onOpenRepos = { navigator.push(ExtensionReposSectionsScreen(media)) },
                    onRefresh = { refreshExtensions(media, animeModel, mangaModel) },
                ),
            )

            trustRow?.let { row ->
                ExtensionTrustDialog(
                    onClickConfirm = {
                        operations.trust(row)
                        trustKey = null
                    },
                    onClickDismiss = {
                        operations.uninstall(row)
                        trustKey = null
                    },
                    onDismissRequest = { trustKey = null },
                )
            }
            removalRow?.let { row ->
                ExtensionUninstallConfirmation(
                    extensionName = row.name,
                    onClickConfirm = { operations.uninstall(row) },
                    onDismissRequest = { removalKey = null },
                )
            }
        },
    )
}

private fun extensionFilterScreen(media: BrowseMedia) = when (media) {
    BrowseMedia.ANIME -> AnimeExtensionFilterScreen()
    BrowseMedia.MANGA -> MangaExtensionFilterScreen()
    else -> BrowseExtensionFilterScreen()
}

private fun extensionDetailsScreen(row: BrowseExtensionRow) = when (row) {
    is BrowseExtensionRow.Anime -> AnimeExtensionDetailsScreen(row.pkgName)
    is BrowseExtensionRow.Manga -> MangaExtensionDetailsScreen(row.pkgName)
}

private fun extensionWebView(row: BrowseExtensionRow): WebViewScreen? {
    val source = when (row) {
        is BrowseExtensionRow.Anime -> (row.item.extension as? AnimeExtension.Available)?.sources?.firstOrNull()
            ?.let { Triple(it.baseUrl, it.name, it.id) }
        is BrowseExtensionRow.Manga -> (row.item.extension as? MangaExtension.Available)?.sources?.firstOrNull()
            ?.let { Triple(it.baseUrl, it.name, it.id) }
    }
    return source?.let { (url, name, id) -> WebViewScreen(url = url, initialTitle = name, sourceId = id) }
}

private class ExtensionRowOperations(
    private val anime: AnimeExtensionsScreenModel,
    private val manga: MangaExtensionsScreenModel,
) {
    fun install(row: BrowseExtensionRow) {
        when (row) {
            is BrowseExtensionRow.Anime -> (row.item.extension as? AnimeExtension.Available)?.let(
                anime::installExtension,
            )
            is BrowseExtensionRow.Manga -> (row.item.extension as? MangaExtension.Available)?.let(
                manga::installExtension,
            )
        }
    }

    fun update(row: BrowseExtensionRow) {
        when (row) {
            is BrowseExtensionRow.Anime -> (row.item.extension as? AnimeExtension.Installed)?.let(
                anime::updateExtension,
            )
            is BrowseExtensionRow.Manga -> (row.item.extension as? MangaExtension.Installed)?.let(
                manga::updateExtension,
            )
        }
    }

    fun cancel(row: BrowseExtensionRow) {
        when (row) {
            is BrowseExtensionRow.Anime -> anime.cancelInstallUpdateExtension(row.item.extension)
            is BrowseExtensionRow.Manga -> manga.cancelInstallUpdateExtension(row.item.extension)
        }
    }

    fun retry(row: BrowseExtensionRow) {
        when (row) {
            is BrowseExtensionRow.Anime -> anime.retryInstallUpdateExtension(row.item.extension)
            is BrowseExtensionRow.Manga -> manga.retryInstallUpdateExtension(row.item.extension)
        }
    }

    fun dismissError(row: BrowseExtensionRow) {
        when (row) {
            is BrowseExtensionRow.Anime -> anime.dismissInstallError(row.item.extension)
            is BrowseExtensionRow.Manga -> manga.dismissInstallError(row.item.extension)
        }
    }

    fun trust(row: BrowseExtensionRow) {
        when (row) {
            is BrowseExtensionRow.Anime -> (row.item.extension as? AnimeExtension.Untrusted)?.let(anime::trustExtension)
            is BrowseExtensionRow.Manga -> (row.item.extension as? MangaExtension.Untrusted)?.let(manga::trustExtension)
        }
    }

    fun uninstall(row: BrowseExtensionRow) {
        when (row) {
            is BrowseExtensionRow.Anime -> anime.uninstallExtension(row.item.extension)
            is BrowseExtensionRow.Manga -> manga.uninstallExtension(row.item.extension)
        }
    }
}
