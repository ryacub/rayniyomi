package eu.kanade.tachiyomi.ui.library.all

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.library.resetSharedDisplayPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
class AllLibrarySettingsScreenModel(
    val preferences: BasePreferences,
    val libraryPreferences: LibraryPreferences,
    val uiPreferences: UiPreferences,
    trackerManager: TrackerManager,
) : ViewModel() {

    val trackersFlow = trackerManager.loggedInTrackersFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds),
            initialValue = trackerManager.loggedInTrackers(),
        )

    fun toggleFilter(preference: (UiPreferences) -> Preference<TriState>) {
        preference(uiPreferences).getAndSet { it.next() }
    }

    fun setSort(type: AllLibrarySortType, ascending: Boolean) {
        if (type == AllLibrarySortType.RANDOM) uiPreferences.allRandomSortSeed().set(Random.nextInt())
        uiPreferences.allSorting().set(AllLibrarySort(type, ascending))
    }

    fun resetFilters() {
        with(uiPreferences) {
            allFilterDownloaded().delete()
            allFilterUnviewed().delete()
            allFilterStarted().delete()
            allFilterBookmarked().delete()
            allFilterCompleted().delete()
            allFilterIntervalCustom().delete()
            trackersFlow.value.forEach {
                allFilterTrackedAnime(it.id.toInt()).delete()
                allFilterTrackedManga(it.id.toInt()).delete()
            }
        }
    }

    fun resetDisplay() {
        libraryPreferences.resetSharedDisplayPreferences()
        uiPreferences.allPortraitColumns().delete()
        uiPreferences.allLandscapeColumns().delete()
    }

    fun setDisplayMode(mode: LibraryDisplayMode) {
        libraryPreferences.displayMode().set(mode)
    }
}
