package eu.kanade.tachiyomi.ui.download.anime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import tachiyomi.i18n.aniyomi.AYMR

@Composable
fun Screen.animeDownloadTab(
    nestedScrollConnection: NestedScrollConnection,
    newUi: Boolean = false,
    isDownloaderRunning: Boolean = false,
): TabContent {
    val navigator = LocalNavigator.currentOrThrow
    val screenModel = metroViewModel<AnimeDownloadQueueScreenModel>()
    val downloadList by screenModel.state.collectAsStateWithLifecycle()
    val downloadCount by remember {
        derivedStateOf { downloadList.sumOf { it.downloads.size } }
    }

    return TabContent(
        titleRes = AYMR.strings.label_anime,
        searchEnabled = false,
        content = { contentPadding, _ ->
            DownloadQueueScreen(
                contentPadding = contentPadding,
                screenModel = screenModel,
                downloadList = downloadList,
                nestedScrollConnection = nestedScrollConnection,
                newUi = newUi,
                isDownloaderRunning = isDownloaderRunning,
            )
        },
        numberTitle = downloadCount,
        navigateUp = navigator::pop,
    )
}
