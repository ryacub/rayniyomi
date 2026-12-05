package eu.kanade.tachiyomi.ui.browse.anime.migration.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.anime.MigrateAnimeSearchScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.ui.browse.anime.migration.anime.season.MigrateSeasonSelectScreen
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrationCaller
import eu.kanade.tachiyomi.ui.browse.common.migration.applyMigrationSuccess
import eu.kanade.tachiyomi.ui.browse.common.migration.migrationSuccessStep
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.webview.sourceWebViewScreen

class MigrateAnimeSearchScreen(private val animeId: Long) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()

        val screenModel =
            assistedMetroViewModel<MigrateAnimeSearchScreenModel, MigrateAnimeSearchScreenModel.Factory> {
                create(animeId = animeId, initialExtensionFilter = "")
            }
        val state by screenModel.state.collectAsStateWithLifecycle()

        val dialogScreenModel = assistedMetroViewModel<
            AnimeMigrateSearchScreenDialogScreenModel,
            AnimeMigrateSearchScreenDialogScreenModel.Factory,
            > {
            create(animeId = animeId)
        }
        val dialogState by dialogScreenModel.state.collectAsStateWithLifecycle()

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
                                dialogState.anime!!.id,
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
}
