package eu.kanade.tachiyomi.ui.browse.manga.extension.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.browse.manga.MangaExtensionDetailsScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.di.appGraph
import kotlinx.coroutines.flow.collectLatest
import tachiyomi.presentation.core.screens.LoadingScreen

data class MangaExtensionDetailsScreen(
    private val pkgName: String,
) : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val screenModel =
            assistedMetroViewModel<MangaExtensionDetailsScreenModel, MangaExtensionDetailsScreenModel.Factory> {
                create(pkgName = pkgName, context = context)
            }
        val state by screenModel.state.collectAsStateWithLifecycle()
        val newUiChanges = remember { appGraph.uiPreferences.newUi().changes() }
        val newUi by newUiChanges.collectAsStateWithLifecycle(initialValue = null)

        if (state.isLoading || newUi == null) {
            LoadingScreen()
            return
        }

        val navigator = LocalNavigator.currentOrThrow

        MangaExtensionDetailsScreen(
            navigateUp = navigator::pop,
            state = state,
            onClickSourcePreferences = { navigator.push(MangaSourcePreferencesScreen(it)) },
            onClickEnableAll = { screenModel.toggleSources(true) },
            onClickDisableAll = { screenModel.toggleSources(false) },
            onClickClearCookies = screenModel::clearCookies,
            onClickUninstall = screenModel::uninstallExtension,
            onClickSource = screenModel::toggleSource,
            onClickIncognito = screenModel::toggleIncognito,
            newUi = newUi == true,
        )

        LaunchedEffect(Unit) {
            screenModel.events.collectLatest { event ->
                if (event is MangaExtensionDetailsEvent.Uninstalled) {
                    navigator.pop()
                }
            }
        }
    }
}
