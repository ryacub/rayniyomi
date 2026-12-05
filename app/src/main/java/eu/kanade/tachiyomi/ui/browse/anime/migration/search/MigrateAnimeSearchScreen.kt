package eu.kanade.tachiyomi.ui.browse.anime.migration.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.anime.MigrateAnimeSearchScreen
import eu.kanade.presentation.browse.globalsearch.GlobalSearchRedesignScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.anime.migration.anime.season.MigrateSeasonSelectScreen
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrateSearchScreenModel
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrationCaller
import eu.kanade.tachiyomi.ui.browse.common.migration.applyMigrationSuccess
import eu.kanade.tachiyomi.ui.browse.common.migration.migrationSuccessStep
import eu.kanade.tachiyomi.ui.browse.globalsearch.SearchSource
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.webview.sourceWebViewScreen
import tachiyomi.domain.entries.anime.model.Anime

class MigrateAnimeSearchScreen(private val animeId: Long) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()

        val newUiPreference = remember { appGraph.uiPreferences.newUi().changes() }
        val newUi by newUiPreference.collectAsStateWithLifecycle(initialValue = null)
        if (newUi == null) return

        val dialogScreenModel = assistedMetroViewModel<
            AnimeMigrateSearchScreenDialogScreenModel,
            AnimeMigrateSearchScreenDialogScreenModel.Factory,
            > {
            create(animeId = animeId)
        }
        val dialogState by dialogScreenModel.state.collectAsStateWithLifecycle()

        if (newUi == true) {
            RedesignBody(dialogScreenModel, dialogState.anime)
        } else {
            LegacyBody(dialogScreenModel, dialogState)
        }

        when (val dialog = dialogState.dialog) {
            is AnimeMigrateSearchScreenDialogScreenModel.Dialog.Migrate -> {
                MigrateAnimeDialog(
                    oldAnime = dialogState.anime!!,
                    newAnime = dialog.anime,
                    screenModel = metroViewModel<MigrateAnimeDialogScreenModel>(),
                    onDismissRequest = { dialogScreenModel.setDialog(null) },
                    onClickTitle = {
                        navigator.push(AnimeScreen(dialog.anime.id, true))
                    },
                    onClickSeasons = { navigator.push(MigrateSeasonSelectScreen(dialogState.anime!!, dialog.anime)) },
                    onPopScreen = {
                        applyMigrationSuccess(
                            migrationSuccessStep(
                                MigrationCaller.MigrationSearch,
                                MigrationMedia.Anime,
                                animeId,
                                dialog.anime.id,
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
        dialogScreenModel: AnimeMigrateSearchScreenDialogScreenModel,
        dialogAnime: Anime?,
    ) {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = assistedMetroViewModel<MigrateSearchScreenModel, MigrateSearchScreenModel.Factory> {
            create(migrationMedia = MigrationMedia.Anime, entryId = animeId)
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
                val old = dialogAnime
                if (source is SearchSource.Anime && old != null) {
                    navigator.push(AnimeSourceSearchScreen(old, source.id, state.searchQuery))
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
            onClickManga = {},
            onClickAnime = {
                dialogScreenModel.setDialog(AnimeMigrateSearchScreenDialogScreenModel.Dialog.Migrate(it))
            },
            onLongClickAnime = { navigator.push(AnimeScreen(it.id, true)) },
            showMediaChips = false,
            originSourceId = originSource,
        )
    }

    @Composable
    private fun LegacyBody(
        dialogScreenModel: AnimeMigrateSearchScreenDialogScreenModel,
        dialogState: AnimeMigrateSearchScreenDialogScreenModel.State,
    ) {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel =
            assistedMetroViewModel<MigrateAnimeSearchScreenModel, MigrateAnimeSearchScreenModel.Factory> {
                create(animeId = animeId, initialExtensionFilter = "")
            }
        val state by screenModel.state.collectAsStateWithLifecycle()

        MigrateAnimeSearchScreen(
            state = state,
            fromSourceId = dialogState.anime?.source,
            navigateUp = navigator::pop,
            onChangeSearchQuery = screenModel::updateSearchQuery,
            onSearch = { screenModel.search() },
            getAnime = { screenModel.getAnime(it) },
            onChangeSearchFilter = screenModel::setSourceFilter,
            onToggleResults = screenModel::toggleFilterResults,
            onRetrySource = screenModel::retrySource,
            onWebViewSource = { source -> sourceWebViewScreen(source)?.let(navigator::push) },
            onClickSource = {
                navigator.push(
                    AnimeSourceSearchScreen(dialogState.anime!!, it.id, state.searchQuery),
                )
            },
            onClickItem = {
                dialogScreenModel.setDialog(
                    (AnimeMigrateSearchScreenDialogScreenModel.Dialog.Migrate(it)),
                )
            },
            onLongClickItem = { navigator.push(AnimeScreen(it.id, true)) },
        )
    }
}
