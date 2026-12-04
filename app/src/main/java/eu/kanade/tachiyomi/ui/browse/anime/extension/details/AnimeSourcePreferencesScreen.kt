package eu.kanade.tachiyomi.ui.browse.anime.extension.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.core.util.ifAnimeSourcesLoaded
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.animesource.ConfigurableAnimeSource
import eu.kanade.tachiyomi.animesource.sourcePreferences
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.sourceprefs.SourcePreferencesLoading
import eu.kanade.tachiyomi.ui.browse.sourceprefs.SourcePreferencesScaffold
import eu.kanade.tachiyomi.ui.browse.sourceprefs.buildSourcePreferenceScreen
import tachiyomi.data.source.anime.AnimeSourceGateway

class AnimeSourcePreferencesScreen(val sourceId: Long) : Screen() {

    @Composable
    override fun Content() {
        val newUiChanges = remember { appGraph.uiPreferences.newUi().changes() }
        val newUi by newUiChanges.collectAsStateWithLifecycle(initialValue = null)

        if (!ifAnimeSourcesLoaded() || newUi == null) {
            SourcePreferencesLoading(newUi)
            return
        }

        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val source = remember(sourceId) {
            appGraph.animeSourceManager.getOrStub(sourceId)
        }

        val sourcePrefs = remember(sourceId, source) {
            if (source is ConfigurableAnimeSource) {
                source.sourcePreferences()
            } else {
                sourcePreferences("source_$sourceId")
            }
        }
        val preferenceScreen = remember(sourceId, sourcePrefs) {
            buildSourcePreferenceScreen(
                context = context,
                sourcePreferences = sourcePrefs,
            ) { screen ->
                if (source is ConfigurableAnimeSource) {
                    AnimeSourceGateway.setupPreferences(source, screen)
                }
            }
        }

        SourcePreferencesScaffold(
            title = AnimeSourceGateway.displayName(source),
            sourceName = source.name,
            preferenceScreen = preferenceScreen,
            sourcePreferences = sourcePrefs,
            newUi = newUi == true,
            navigateUp = navigator::pop,
        )
    }
}
