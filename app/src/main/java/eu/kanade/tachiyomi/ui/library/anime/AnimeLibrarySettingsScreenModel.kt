package eu.kanade.tachiyomi.ui.library.anime

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.library.resetSharedDisplayPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.category.anime.interactor.SetAnimeDisplayMode
import tachiyomi.domain.category.anime.interactor.SetSortModeForAnimeCategory
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
class AnimeLibrarySettingsScreenModel(
    val preferences: BasePreferences,
    val libraryPreferences: LibraryPreferences,
    private val setAnimeDisplayMode: SetAnimeDisplayMode,
    private val setSortModeForCategory: SetSortModeForAnimeCategory,
    trackerManager: TrackerManager,
) : ViewModel() {

    val trackersFlow = trackerManager.loggedInTrackersFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds),
            initialValue = trackerManager.loggedInTrackers(),
        )

    fun toggleFilter(preference: (LibraryPreferences) -> Preference<TriState>) {
        preference(libraryPreferences).getAndSet {
            it.next()
        }
    }

    fun toggleTracker(id: Int) {
        toggleFilter { libraryPreferences.filterTrackedAnime(id) }
    }

    fun setFilter(preference: (LibraryPreferences) -> Preference<TriState>, state: TriState) {
        preference(libraryPreferences).set(state)
    }

    fun setTracker(id: Int, state: TriState) {
        setFilter({ it.filterTrackedAnime(id) }, state)
    }

    fun resetFilters() {
        with(libraryPreferences) {
            filterDownloadedAnime().delete()
            filterUnseen().delete()
            filterStartedAnime().delete()
            filterBookmarkedAnime().delete()
            filterCompletedAnime().delete()
            filterIntervalCustom().delete()
            trackersFlow.value.forEach { filterTrackedAnime(it.id.toInt()).delete() }
        }
    }

    fun resetDisplay() {
        libraryPreferences.resetSharedDisplayPreferences()
        libraryPreferences.animePortraitColumns().delete()
        libraryPreferences.animeLandscapeColumns().delete()
    }

    fun setDisplayMode(mode: LibraryDisplayMode) {
        setAnimeDisplayMode.await(mode)
    }

    fun setSort(
        category: Category?,
        mode: AnimeLibrarySort.Type,
        direction: AnimeLibrarySort.Direction,
    ) {
        viewModelScope.launchIO {
            setSortModeForCategory.await(category, mode, direction)
        }
    }
}
