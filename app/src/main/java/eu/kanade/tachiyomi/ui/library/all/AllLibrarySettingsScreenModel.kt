package eu.kanade.tachiyomi.ui.library.all

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.AllTrackedFilterPair
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.data.track.AnimeTracker
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.MangaTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.library.resetSharedDisplayPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.newUiDisplayMode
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

    val displayMode = libraryPreferences.displayMode().changes()
        .map { newUiDisplayMode(libraryPreferences.displayMode()) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds),
            newUiDisplayMode(libraryPreferences.displayMode()),
        )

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
                resetAllTrackedFilterPair(it.id.toInt())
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

    fun isTrackerFilterMixed(
        anime: TriState,
        manga: TriState,
        tracker: BaseTracker,
    ): Boolean {
        val supportsAnime = tracker is AnimeTracker
        val supportsManga = tracker is MangaTracker
        return if (supportsAnime && supportsManga) {
            anime != manga
        } else if (supportsAnime) {
            manga != TriState.DISABLED
        } else {
            anime != TriState.DISABLED
        }
    }

    fun toggleTrackerFilter(tracker: BaseTracker) {
        val trackerId = tracker.id.toInt()
        val pair = uiPreferences.allTrackedFilterPair(trackerId)
        val mixed = isTrackerFilterMixed(pair.anime, pair.manga, tracker)
        val next = if (mixed) {
            TriState.ENABLED_IS
        } else {
            (if (tracker is AnimeTracker) pair.anime else pair.manga).next()
        }
        val supportsAnime = tracker is AnimeTracker
        val supportsManga = tracker is MangaTracker
        when {
            supportsAnime && supportsManga ->
                uiPreferences.setAllTrackedFilterPair(trackerId, AllTrackedFilterPair(next, next))
            supportsAnime && mixed ->
                uiPreferences.setAllTrackedFilterPair(
                    trackerId,
                    AllTrackedFilterPair(next, TriState.DISABLED),
                )
            supportsManga && mixed ->
                uiPreferences.setAllTrackedFilterPair(
                    trackerId,
                    AllTrackedFilterPair(TriState.DISABLED, next),
                )
            supportsAnime -> uiPreferences.setAllTrackedAnimeFilter(trackerId, next)
            supportsManga -> uiPreferences.setAllTrackedMangaFilter(trackerId, next)
        }
    }
}
