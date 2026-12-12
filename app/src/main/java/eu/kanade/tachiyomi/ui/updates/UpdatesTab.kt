package eu.kanade.tachiyomi.ui.updates

import android.content.Context
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.MediaChip
import eu.kanade.presentation.components.MediaChipRow
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.download.DownloadsTab
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.updates.anime.animeUpdatesTab
import eu.kanade.tachiyomi.ui.updates.manga.mangaUpdatesTab
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

data object UpdatesTab : Tab {

    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current.key == key
            val image = AnimatedImageVector.animatedVectorResource(R.drawable.anim_updates_enter)
            val index: UShort = when (currentMovedNavStyle()) {
                NavStyle.MOVE_UPDATES_TO_MORE -> 5u
                NavStyle.MOVE_HISTORY_TO_MORE -> 2u
                NavStyle.MOVE_BROWSE_TO_MORE -> 2u
                NavStyle.MOVE_MANGA_TO_MORE -> 1u
                null -> 1u
            }
            return TabOptions(
                index = index,
                title = stringResource(MR.strings.label_recent_updates),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }
    override suspend fun onReselect(navigator: Navigator) {
        navigator.push(DownloadsTab)
    }

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val newUi by remember { appGraph.uiPreferences.newUi() }.collectAsStateWithLifecycle()

        if (newUi) {
            UpdatesMediaContent(context)
        } else {
            val fromMore = currentMovedNavStyle() == NavStyle.MOVE_UPDATES_TO_MORE
            TabbedScreen(
                titleRes = MR.strings.label_recent_updates,
                tabs = persistentListOf(
                    animeUpdatesTab(context, fromMore),
                    mangaUpdatesTab(context, fromMore),
                ),
            )
        }

        LaunchedEffect(Unit) {
            (context as? MainActivity)?.ready = true
        }
    }

    @Composable
    private fun UpdatesMediaContent(context: Context) {
        val chipPreference = remember { appGraph.uiPreferences.updatesMediaChip() }
        val chip by chipPreference.collectAsStateWithLifecycle()
        val tab = when (chip) {
            UpdatesMedia.ANIME -> animeUpdatesTab(context, fromMore = false, newLayout = true)
            UpdatesMedia.MANGA -> mangaUpdatesTab(context, fromMore = false, newLayout = true)
        }
        val chips = listOf(
            MediaChip(UpdatesMedia.ANIME, stringResource(AYMR.strings.label_anime), Icons.Outlined.PlayCircle),
            MediaChip(UpdatesMedia.MANGA, stringResource(AYMR.strings.label_manga), Icons.Outlined.Book),
        )

        UpdatesMediaScaffold(
            chips = chips,
            selected = chip,
            onSelect = chipPreference::set,
            tab = tab,
        )
    }
}

@Composable
internal fun UpdatesMediaScaffold(
    chips: List<MediaChip<UpdatesMedia>>,
    selected: UpdatesMedia,
    onSelect: (UpdatesMedia) -> Unit,
    tab: TabContent,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        topBar = {
            AppBar(
                title = stringResource(MR.strings.label_recent_updates),
                actions = { AppBarActions(tab.actions) },
                actionModeActions = { AppBarActions(tab.actions) },
                actionModeCounter = tab.numberTitle,
                onCancelActionMode = tab.cancelAction,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        val layoutDirection = LocalLayoutDirection.current
        Column(
            modifier = Modifier.padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(layoutDirection),
                end = contentPadding.calculateEndPadding(layoutDirection),
            ).consumeWindowInsets(contentPadding),
        ) {
            if (tab.numberTitle == 0) {
                MediaChipRow(chips = chips, selected = selected, onSelect = onSelect)
            }
            key(selected) {
                tab.content(PaddingValues(bottom = contentPadding.calculateBottomPadding()), snackbarHostState)
            }
        }
    }
}

private const val TAB_ANIME = 0
private const val TAB_MANGA = 1
