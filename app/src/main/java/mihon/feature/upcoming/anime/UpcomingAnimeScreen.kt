package mihon.feature.upcoming.anime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.CategoryFilterSheet
import eu.kanade.presentation.components.categoryFilterCount
import eu.kanade.presentation.updates.UpdatesCategoryFilterDialog
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

class UpcomingAnimeScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val newUi = appGraph.uiPreferences.newUi().get()
        val screenModel = metroViewModel<UpcomingAnimeScreenModel>()
        UpcomingAnimeScreenBody(screenModel, newUi, navigator)
    }
}

@Composable
internal fun UpcomingAnimeScreenBody(
    screenModel: UpcomingAnimeScreenModel,
    newUi: Boolean,
    navigator: Navigator,
) {
    val state by screenModel.state.collectAsStateWithLifecycle()

    val hasActiveFilters = screenModel.includedCategories.isNotEmpty() ||
        screenModel.excludedCategories.isNotEmpty()

    UpcomingAnimeScreenContent(
        state = state,
        hasActiveFilters = hasActiveFilters,
        setSelectedYearMonth = screenModel::setSelectedYearMonth,
        onClickUpcoming = { navigator.push(AnimeScreen(it.id)) },
        onShowFilterDialog = { screenModel.setDialog(UpcomingAnimeScreenModel.Dialog.Filter) },
        newUi = newUi,
        filterCount = categoryFilterCount(screenModel.includedCategories, screenModel.excludedCategories),
        onClearFilters = screenModel::resetCategories,
    )

    when (val dialog = state.dialog) {
        UpcomingAnimeScreenModel.Dialog.Filter -> {
            val categories = screenModel.categories.collectAsStateWithLifecycle().value
            if (newUi) {
                CategoryFilterSheet(
                    categories = categories,
                    included = screenModel.includedCategories,
                    excluded = screenModel.excludedCategories,
                    detailsText = stringResource(AYMR.strings.upcoming_filter_hidden_note),
                    onCycleCategory = screenModel::cycleCategory,
                    onReset = screenModel::resetCategories,
                    onDismissRequest = { screenModel.setDialog(null) },
                )
            } else {
                UpdatesCategoryFilterDialog(
                    categories = categories,
                    included = screenModel.includedCategories,
                    excluded = screenModel.excludedCategories,
                    detailsText = stringResource(MR.strings.pref_filter_upcoming_categories_details),
                    onCycleCategory = screenModel::cycleCategory,
                    onDismissRequest = { screenModel.setDialog(null) },
                )
            }
        }
        null -> {}
    }
}
