package eu.kanade.tachiyomi.ui.browse

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.BrowseLoadErrorSnackbar
import eu.kanade.presentation.browse.BrowseMigrateContent
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.anime.migration.anime.MigrateAnimeScreen
import eu.kanade.tachiyomi.ui.browse.anime.migration.sources.MigrateAnimeSourceScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.migration.manga.MigrateMangaScreen
import eu.kanade.tachiyomi.ui.browse.manga.migration.sources.MigrateMangaSourceScreenModel
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun redesignedMigrateTab(
    media: BrowseMedia,
    query: String,
    active: Boolean,
    errors: BrowseLoadErrorTracker,
): TabContent {
    val navigator = LocalNavigator.currentOrThrow
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val setMigrateSorting = appGraph.setMigrateSorting
    val animeState by metroViewModel<MigrateAnimeSourceScreenModel>().state.collectAsStateWithLifecycle()
    val mangaState by metroViewModel<MigrateMangaSourceScreenModel>().state.collectAsStateWithLifecycle()
    val state = remember(media, animeState, mangaState, query) {
        browseMigrateContent(media, animeState, mangaState, query)
    }

    return TabContent(
        titleRes = MR.strings.label_migration,
        actions = persistentListOf(
            AppBar.Action(
                title = stringResource(MR.strings.migration_help_guide),
                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                onClick = { uriHandler.openUri("https://aniyomi.org/help/guides/source-migration/") },
            ),
        ),
        content = { padding, snackbar ->
            BrowseLoadErrorSnackbar(active, state.load, errors, snackbar, stringResource(MR.strings.internal_error))
            BrowseMigrateContent(
                state = state,
                contentPadding = padding,
                onOpen = { row ->
                    when (row.source) {
                        is BrowseSourceRow.Anime -> navigator.push(MigrateAnimeScreen(row.source.id))
                        is BrowseSourceRow.Manga -> navigator.push(MigrateMangaScreen(row.source.id))
                    }
                },
                onCopy = { row ->
                    val id = row.source.id.toString()
                    context.copyToClipboard(id, id)
                },
                onSort = { setMigrateSorting.await(it.mode, it.direction) },
            )
        },
    )
}
