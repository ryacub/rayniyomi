package eu.kanade.tachiyomi.ui.history

import android.content.Context
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.history.anime.AnimeHistoryScreenModel
import eu.kanade.tachiyomi.ui.history.anime.animeHistoryTab
import eu.kanade.tachiyomi.ui.history.manga.MangaHistoryScreenModel
import eu.kanade.tachiyomi.ui.history.manga.mangaHistoryTab
import eu.kanade.tachiyomi.ui.main.MainActivity
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

data object HistoriesTab : Tab {

    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current.key == key
            val image = AnimatedImageVector.animatedVectorResource(R.drawable.anim_history_enter)
            val index: UShort = when (currentMovedNavStyle()) {
                NavStyle.MOVE_HISTORY_TO_MORE -> 5u
                NavStyle.MOVE_BROWSE_TO_MORE -> 3u
                else -> 2u
            }
            return TabOptions(
                index = index,
                title = stringResource(MR.strings.history),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }

    private val reselectEvents = Channel<Unit>()

    override suspend fun onReselect(navigator: Navigator) {
        reselectEvents.trySend(Unit)
    }

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val newUi by remember { appGraph.uiPreferences.newUi() }.collectAsStateWithLifecycle()
        val currentNewUi by rememberUpdatedState(newUi)
        val chipPreference = remember { appGraph.uiPreferences.historyMediaChip() }
        val animeHistoryScreenModel = metroViewModel<AnimeHistoryScreenModel>()
        val mangaHistoryScreenModel = metroViewModel<MangaHistoryScreenModel>()
        val pagerState = rememberPagerState { 2 }

        if (newUi) {
            HistoryMediaContent(animeHistoryScreenModel, mangaHistoryScreenModel, chipPreference)
        } else {
            HistoryTabbedContent(context, animeHistoryScreenModel, mangaHistoryScreenModel, pagerState)
        }

        LaunchedEffect(Unit) {
            reselectEvents.receiveAsFlow().collect {
                resumeNewestEntry(
                    media = historyMediaOnScreen(currentNewUi, chipPreference.get(), pagerState.currentPage),
                    anime = animeHistoryScreenModel.state.value.historyRows(),
                    manga = mangaHistoryScreenModel.state.value.historyRows(),
                    resumeAnime = animeHistoryScreenModel::getNextEpisodeForAnime,
                    resumeManga = mangaHistoryScreenModel::getNextChapterForManga,
                )
            }
        }

        LaunchedEffect(Unit) {
            (context as? MainActivity)?.ready = true
        }
    }

    @Composable
    private fun HistoryTabbedContent(
        context: Context,
        animeHistoryScreenModel: AnimeHistoryScreenModel,
        mangaHistoryScreenModel: MangaHistoryScreenModel,
        pagerState: PagerState,
    ) {
        val fromMore = currentMovedNavStyle() == NavStyle.MOVE_HISTORY_TO_MORE
        // Hoisted for history tab's search bar
        val mangaSearchQuery by mangaHistoryScreenModel.query.collectAsStateWithLifecycle()
        val animeSearchQuery by animeHistoryScreenModel.query.collectAsStateWithLifecycle()

        TabbedScreen(
            titleRes = MR.strings.label_recent_manga,
            tabs = persistentListOf(
                animeHistoryTab(context, fromMore),
                mangaHistoryTab(context, fromMore),
            ),
            state = pagerState,
            mangaSearchQuery = mangaSearchQuery,
            onChangeMangaSearchQuery = mangaHistoryScreenModel::search,
            animeSearchQuery = animeSearchQuery,
            onChangeAnimeSearchQuery = animeHistoryScreenModel::search,
        )
    }
}

private const val TAB_ANIME = 0
private const val TAB_MANGA = 1
