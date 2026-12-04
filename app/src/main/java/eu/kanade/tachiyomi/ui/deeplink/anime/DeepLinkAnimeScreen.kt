package eu.kanade.tachiyomi.ui.deeplink.anime

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchMedia
import eu.kanade.tachiyomi.ui.browse.globalsearch.globalSearchScreen
import eu.kanade.tachiyomi.ui.deeplink.DeepLinkNoResults
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.player.PlayerActivity
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen

class DeepLinkAnimeScreen(
    val query: String = "",
) : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        val screenModel =
            assistedMetroViewModel<DeepLinkAnimeScreenModel, DeepLinkAnimeScreenModel.Factory> { create(query = query) }
        val state by screenModel.state.collectAsStateWithLifecycle()
        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(MR.strings.action_search_hint),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            when (state) {
                is DeepLinkAnimeScreenModel.State.Loading -> {
                    LoadingScreen(Modifier.padding(contentPadding))
                }
                is DeepLinkAnimeScreenModel.State.NoResults -> {
                    DeepLinkNoResults {
                        navigator.replace(
                            globalSearchScreen(
                                GlobalSearchMedia.ANIME,
                                query,
                                newUi = appGraph.uiPreferences.newUi().get(),
                            ),
                        )
                    }
                }
                is DeepLinkAnimeScreenModel.State.Error -> {
                    val errorState = state as DeepLinkAnimeScreenModel.State.Error
                    EmptyScreen(
                        message = with(context) { errorState.error.formattedMessage },
                        modifier = Modifier.padding(contentPadding),
                    )
                }
                is DeepLinkAnimeScreenModel.State.Result -> {
                    val resultState = state as DeepLinkAnimeScreenModel.State.Result
                    if (resultState.episodeId == null) {
                        navigator.replace(
                            AnimeScreen(
                                resultState.anime.id,
                                true,
                            ),
                        )
                    } else {
                        navigator.pop()
                        PlayerActivity.newIntent(
                            context,
                            resultState.anime.id,
                            resultState.episodeId,
                        ).also(context::startActivity)
                    }
                }
            }
        }
    }
}
