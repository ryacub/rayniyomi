package eu.kanade.tachiyomi.ui.browse.anime.migration.anime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.browse.anime.MigrateAnimeScreen
import eu.kanade.presentation.browse.migration.MigrationTitleItem
import eu.kanade.presentation.browse.migration.MigrationTitleListRedesign
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeSearchScreen
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.recovery.RecoveryMedia
import eu.kanade.tachiyomi.ui.recovery.RecoveryScreen
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.flow.collectLatest
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.screens.LoadingScreen

data class MigrateAnimeScreen(
    private val sourceId: Long,
) : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = assistedMetroViewModel<MigrateAnimeScreenModel, MigrateAnimeScreenModel.Factory> {
            create(sourceId)
        }

        val state by screenModel.state.collectAsStateWithLifecycle()

        if (state.isLoading) {
            LoadingScreen()
            return
        }

        val newUiPreference = remember { appGraph.uiPreferences.newUi().changes() }
        val newUi by newUiPreference.collectAsStateWithLifecycle(initialValue = null)
        if (newUi == null) return

        val onClickRecover = {
            navigator.push(RecoveryScreen(RecoveryMedia.ANIME, sourceId, state.source?.name))
        }
        if (newUi == true) {
            MigrationTitleListRedesign(
                title = state.source?.name.orEmpty(),
                titles = state.titles.map { MigrationTitleItem(it.id, it.title, it) },
                navigateUp = navigator::pop,
                onClickItem = { navigator.push(MigrateAnimeSearchScreen(it)) },
                onClickCover = { navigator.push(AnimeScreen(it)) },
                onClickRecover = onClickRecover,
            )
        } else {
            MigrateAnimeScreen(
                navigateUp = navigator::pop,
                title = state.source!!.name,
                state = state,
                onClickItem = { navigator.push(MigrateAnimeSearchScreen(it.id)) },
                onClickCover = { navigator.push(AnimeScreen(it.id)) },
                onClickRecover = onClickRecover,
            )
        }

        LaunchedEffect(Unit) {
            screenModel.events.collectLatest { event ->
                when (event) {
                    MigrationAnimeEvent.FailedFetchingFavorites -> {
                        context.toast(MR.strings.internal_error)
                    }
                }
            }
        }
    }
}
