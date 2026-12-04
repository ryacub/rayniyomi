package eu.kanade.tachiyomi.ui.browse.sourceprefs

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.preference.PreferenceScreen
import eu.kanade.presentation.components.AppBar
import tachiyomi.presentation.core.components.material.Scaffold

@Composable
fun SourcePreferencesScaffold(
    title: String,
    sourceName: String,
    preferenceScreen: PreferenceScreen,
    sourcePreferences: SharedPreferences,
    newUi: Boolean,
    navigateUp: () -> Unit,
) {
    Scaffold(
        topBar = {
            AppBar(
                title = title,
                navigateUp = navigateUp,
                scrollBehavior = it,
            )
        },
    ) { contentPadding ->
        SourcePreferencesContent(
            preferenceScreen = preferenceScreen,
            sourcePreferences = sourcePreferences,
            contentPadding = contentPadding,
            newUi = newUi,
        )
    }
}
