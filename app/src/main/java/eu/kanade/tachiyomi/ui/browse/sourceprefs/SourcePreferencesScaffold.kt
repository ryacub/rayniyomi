package eu.kanade.tachiyomi.ui.browse.sourceprefs

import android.content.SharedPreferences
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.preference.PreferenceScreen
import eu.kanade.presentation.components.AppBar
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun SourcePreferencesScaffold(
    title: String,
    sourceName: String,
    preferenceScreen: PreferenceScreen,
    sourcePreferences: SharedPreferences,
    newUi: Boolean,
    navigateUp: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val rejectedMessage = stringResource(MR.strings.pref_source_preference_rejected, sourceName)

    Scaffold(
        topBar = {
            AppBar(
                title = title,
                navigateUp = navigateUp,
                scrollBehavior = it,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { contentPadding ->
        SourcePreferencesContent(
            preferenceScreen = preferenceScreen,
            sourcePreferences = sourcePreferences,
            contentPadding = contentPadding,
            newUi = newUi,
            onChangeRejected = {
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(rejectedMessage)
                }
            },
        )
    }
}

@Composable
fun SourcePreferencesLoading(newUi: Boolean?) {
    if (newUi == true) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    } else {
        LoadingScreen()
    }
}
