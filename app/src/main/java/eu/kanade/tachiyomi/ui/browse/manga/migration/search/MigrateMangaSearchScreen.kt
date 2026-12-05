package eu.kanade.tachiyomi.ui.browse.manga.migration.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.globalsearch.GlobalSearchRedesignScreen
import eu.kanade.presentation.browse.manga.MigrateMangaSearchScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrateSearchScreenModel
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrationCaller
import eu.kanade.tachiyomi.ui.browse.common.migration.applyMigrationSuccess
import eu.kanade.tachiyomi.ui.browse.common.migration.migrationSuccessStep
import eu.kanade.tachiyomi.ui.browse.globalsearch.SearchSource
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.webview.sourceWebViewScreen
import tachiyomi.domain.entries.manga.model.Manga

class MigrateMangaSearchScreen(private val mangaId: Long) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()

        val newUiPreference = remember { appGraph.uiPreferences.newUi().changes() }
        val newUi by newUiPreference.collectAsStateWithLifecycle(initialValue = null)
        if (newUi == null) return

        val dialogScreenModel = assistedMetroViewModel<
            MangaMigrateSearchScreenDialogScreenModel,
            MangaMigrateSearchScreenDialogScreenModel.Factory,
            > {
            create(mangaId = mangaId)
        }
        val dialogState by dialogScreenModel.state.collectAsStateWithLifecycle()

        if (newUi == true) {
            RedesignBody(dialogScreenModel, dialogState.manga)
        } else {
            LegacyBody(dialogScreenModel, dialogState)
        }

        when (val dialog = dialogState.dialog) {
            is MangaMigrateSearchScreenDialogScreenModel.Dialog.Migrate -> {
                MigrateMangaDialog(
                    oldManga = dialogState.manga!!,
                    newManga = dialog.manga,
                    screenModel = metroViewModel<MigrateMangaDialogScreenModel>(),
                    onDismissRequest = { dialogScreenModel.setDialog(null) },
                    onClickTitle = {
                        navigator.push(MangaScreen(dialog.manga.id, true))
                    },
                    onPopScreen = {
                        applyMigrationSuccess(
                            migrationSuccessStep(
                                MigrationCaller.MigrationSearch,
                                MigrationMedia.Manga,
                                mangaId,
                                dialog.manga.id,
                            ),
                            navigator,
                            scope,
                            { dialogScreenModel.setDialog(null) },
                        )
                    },
                )
            }
            else -> {}
        }
    }

    @Composable
    private fun RedesignBody(
        dialogScreenModel: MangaMigrateSearchScreenDialogScreenModel,
        dialogManga: Manga?,
    ) {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = assistedMetroViewModel<MigrateSearchScreenModel, MigrateSearchScreenModel.Factory> {
            create(migrationMedia = MigrationMedia.Manga, entryId = mangaId)
        }
        val state by screenModel.state.collectAsStateWithLifecycle()
        val originSource by screenModel.originSource.collectAsStateWithLifecycle()

        GlobalSearchRedesignScreen(
            state = state,
            navigateUp = navigator::pop,
            onChangeSearchQuery = screenModel::updateSearchQuery,
            onSearch = { screenModel.search() },
            onChangeMedia = screenModel::setMedia,
            onChangeSourceFilter = screenModel::setSourceFilter,
            onToggleResults = screenModel::toggleFilterResults,
            animeState = { screenModel.animeState(it) },
            mangaState = { screenModel.mangaState(it) },
            onClickSource = { source ->
                val old = dialogManga
                if (source is SearchSource.Manga && old != null) {
                    navigator.push(MangaSourceSearchScreen(old, source.id, state.searchQuery))
                }
            },
            onRetrySource = screenModel::retrySource,
            onWebViewSource = { source ->
                val webView = when (source) {
                    is SearchSource.Anime -> sourceWebViewScreen(source.source)
                    is SearchSource.Manga -> sourceWebViewScreen(source.source)
                }
                webView?.let(navigator::push)
            },
            onClickAnime = {},
            onClickManga = {
                dialogScreenModel.setDialog(MangaMigrateSearchScreenDialogScreenModel.Dialog.Migrate(it))
            },
            onLongClickManga = { navigator.push(MangaScreen(it.id, true)) },
            showMediaChips = false,
            originSourceId = originSource,
        )
    }

    @Composable
    private fun LegacyBody(
        dialogScreenModel: MangaMigrateSearchScreenDialogScreenModel,
        dialogState: MangaMigrateSearchScreenDialogScreenModel.State,
    ) {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel =
            assistedMetroViewModel<MigrateMangaSearchScreenModel, MigrateMangaSearchScreenModel.Factory> {
                create(mangaId = mangaId, initialExtensionFilter = "")
            }
        val state by screenModel.state.collectAsStateWithLifecycle()

        MigrateMangaSearchScreen(
            state = state,
            fromSourceId = dialogState.manga?.source,
            navigateUp = navigator::pop,
            onChangeSearchQuery = screenModel::updateSearchQuery,
            onSearch = { screenModel.search() },
            getManga = { screenModel.getManga(it) },
            onChangeSearchFilter = screenModel::setSourceFilter,
            onToggleResults = screenModel::toggleFilterResults,
            onRetrySource = screenModel::retrySource,
            onWebViewSource = { source -> sourceWebViewScreen(source)?.let(navigator::push) },
            onClickSource = {
                navigator.push(
                    MangaSourceSearchScreen(dialogState.manga!!, it.id, state.searchQuery),
                )
            },
            onClickItem = {
                dialogScreenModel.setDialog(
                    MangaMigrateSearchScreenDialogScreenModel.Dialog.Migrate(it),
                )
            },
            onLongClickItem = { navigator.push(MangaScreen(it.id, true)) },
        )
    }
}
