package eu.kanade.tachiyomi.ui.library

import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.library.components.LibraryChipRow
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginUiState
import eu.kanade.tachiyomi.ui.library.all.AllLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryTab
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryTab
import eu.kanade.tachiyomi.ui.main.MainActivity
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

data object LibraryTab : Tab {

    @OptIn(ExperimentalAnimationGraphicsApi::class)
    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current.key == key
            val image = AnimatedImageVector.animatedVectorResource(R.drawable.anim_animelibrary_leave)
            return TabOptions(
                index = 0u,
                title = stringResource(MR.strings.label_library),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }

    private fun shownChip(): LibraryMedia = shownLibraryMedia(
        appGraph.uiPreferences.libraryMediaChip().get(),
        appGraph.lightNovelPluginStateManager.uiState.value is LightNovelPluginUiState.Ready,
    )

    override suspend fun onReselect(navigator: Navigator) {
        when (shownChip()) {
            LibraryMedia.ANIME -> AnimeLibraryTab.requestOpenSettingsSheet()
            LibraryMedia.MANGA -> MangaLibraryTab.requestOpenSettingsSheet()
            LibraryMedia.ALL -> AllLibrarySettingsRequests.request()
            LibraryMedia.NOVELS -> Unit
        }
    }

    suspend fun search(query: String) {
        when (shownChip()) {
            LibraryMedia.ANIME -> AnimeLibraryTab.search(query)
            LibraryMedia.MANGA -> MangaLibraryTab.search(query)
            LibraryMedia.ALL, LibraryMedia.NOVELS -> Unit
        }
    }

    @Composable
    override fun Content() {
        val chipPreference = remember { appGraph.uiPreferences.libraryMediaChip() }
        val savedChip by chipPreference.collectAsStateWithLifecycle()
        val novelState by appGraph.lightNovelPluginStateManager.uiState.collectAsStateWithLifecycle()
        val novelsReady = novelState is LightNovelPluginUiState.Ready
        val chip = shownLibraryMedia(savedChip, novelsReady)
        val allScreenModel = metroViewModel<AllLibraryScreenModel>()
        val allState by allScreenModel.state.collectAsStateWithLifecycle()

        val chipRow: @Composable () -> Unit = {
            LibraryChipRow(
                selected = chip,
                onSelect = chipPreference::set,
                showNovels = novelsReady,
                counts = allState.counts,
            )
        }

        when (chip) {
            LibraryMedia.ANIME -> AnimeLibraryTab.LibraryContent(chipRow)
            LibraryMedia.MANGA -> MangaLibraryTab.LibraryContent(chipRow)
            LibraryMedia.NOVELS -> LibraryPanel(chipRow) {
                Button(onClick = appGraph.lightNovelPluginLauncher::launchLibrary) {
                    Text(stringResource(AYMR.strings.library_open_light_novels))
                }
            }
            LibraryMedia.ALL -> AllLibraryTabContent(allScreenModel, chipRow)
        }
    }

    @Composable
    private fun LibraryPanel(chipRow: @Composable () -> Unit, content: @Composable () -> Unit) {
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            (context as? MainActivity)?.ready = true
        }
        Scaffold { contentPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Top,
            ) {
                chipRow()
                content()
            }
        }
    }
}
