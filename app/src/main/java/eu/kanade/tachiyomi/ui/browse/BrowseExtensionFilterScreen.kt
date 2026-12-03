package eu.kanade.tachiyomi.ui.browse

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.extension.anime.interactor.GetAnimeExtensionLanguages
import eu.kanade.domain.extension.manga.interactor.GetMangaExtensionLanguages
import eu.kanade.domain.source.interactor.ToggleLanguage
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.manga.MangaExtensionFilterScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionFilterEvent
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionFilterState
import eu.kanade.tachiyomi.util.system.LocaleHelper
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.screens.LoadingScreen

internal fun mergedExtensionLanguages(
    anime: List<String>,
    manga: List<String>,
    enabled: Set<String>,
): List<String> {
    return (anime + manga).distinct().sortedWith(compareBy<String> { it !in enabled }.then(LocaleHelper.comparator))
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
class BrowseExtensionFilterScreenModel(
    private val preferences: SourcePreferences,
    private val getAnimeLanguages: GetAnimeExtensionLanguages,
    private val getMangaLanguages: GetMangaExtensionLanguages,
    private val toggleLanguage: ToggleLanguage,
) : StateViewModel<MangaExtensionFilterState>(MangaExtensionFilterState.Loading) {

    private val _events: Channel<MangaExtensionFilterEvent> = Channel()
    val events: Flow<MangaExtensionFilterEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            combine(
                getAnimeLanguages.subscribe(),
                getMangaLanguages.subscribe(),
                preferences.enabledLanguages().changes(),
            ) { anime, manga, enabled ->
                MangaExtensionFilterState.Success(
                    languages = mergedExtensionLanguages(anime, manga, enabled).toImmutableList(),
                    enabledLanguages = enabled.toImmutableSet(),
                )
            }
                .catch { throwable ->
                    logcat(LogPriority.ERROR, throwable)
                    _events.send(MangaExtensionFilterEvent.FailedFetchingLanguages)
                }
                .collectLatest { success -> mutableState.update { success } }
        }
    }

    fun toggle(language: String) {
        toggleLanguage.await(language)
    }
}

internal class BrowseExtensionFilterScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = metroViewModel<BrowseExtensionFilterScreenModel>()
        val state by screenModel.state.collectAsStateWithLifecycle()

        LaunchedEffect(Unit) {
            screenModel.events.collectLatest {
                context.toast(MR.strings.internal_error)
            }
        }

        val success = state as? MangaExtensionFilterState.Success
        if (success == null) {
            LoadingScreen()
            return
        }

        MangaExtensionFilterScreen(
            navigateUp = navigator::pop,
            state = success,
            onClickToggle = screenModel::toggle,
        )
    }
}
