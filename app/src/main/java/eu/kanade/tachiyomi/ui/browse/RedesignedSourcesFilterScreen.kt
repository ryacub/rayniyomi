package eu.kanade.tachiyomi.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.BrowseGroupCard
import eu.kanade.presentation.browse.browseCardGap
import eu.kanade.presentation.browse.mediaLabel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.anime.source.AnimeSourcesFilterScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.source.MangaSourcesFilterScreenModel
import eu.kanade.tachiyomi.util.system.LocaleHelper
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.plus

internal class RedesignedSourcesFilterScreen(private val media: BrowseMedia) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val animeModel = if (media != BrowseMedia.MANGA) metroViewModel<AnimeSourcesFilterScreenModel>() else null
        val mangaModel = if (media != BrowseMedia.ANIME) metroViewModel<MangaSourcesFilterScreenModel>() else null
        val anime = animeModel?.state?.collectAsStateWithLifecycle()?.value
        val manga = mangaModel?.state?.collectAsStateWithLifecycle()?.value
        val animeReady = anime as? AnimeSourcesFilterScreenModel.State.Success
        val mangaReady = manga as? MangaSourcesFilterScreenModel.State.Success

        if (anime is AnimeSourcesFilterScreenModel.State.Error || manga is MangaSourcesFilterScreenModel.State.Error) {
            LaunchedEffect(Unit) {
                context.toast(MR.strings.internal_error)
                navigator.pop()
            }
            return
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(MR.strings.label_sources),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { padding ->
            when {
                anime is AnimeSourcesFilterScreenModel.State.Loading ||
                    manga is MangaSourcesFilterScreenModel.State.Loading -> LoadingScreen(Modifier.padding(padding))
                else -> {
                    val enabledLanguages = animeReady?.enabledLanguages ?: mangaReady?.enabledLanguages.orEmpty()
                    val sources = animeReady?.items?.values.orEmpty().flatten().map {
                        FilterSource(
                            BrowseSourceRow.Anime(it),
                            it.id.toString() !in animeReady?.disabledSources.orEmpty(),
                        )
                    } + mangaReady?.items?.values.orEmpty().flatten().map {
                        FilterSource(
                            BrowseSourceRow.Manga(it),
                            it.id.toString() !in mangaReady?.disabledSources.orEmpty(),
                        )
                    }
                    if (sources.isEmpty()) {
                        EmptyScreen(MR.strings.source_filter_empty_screen, modifier = Modifier.padding(padding))
                    } else {
                        BrowseSourcesFilterContent(
                            sources = sources,
                            enabledLanguages = enabledLanguages,
                            padding = padding,
                            onToggleLanguage = { language ->
                                if (animeModel != null) {
                                    animeModel.toggleLanguage(language)
                                } else {
                                    mangaModel?.toggleLanguage(language)
                                }
                            },
                            onToggleSource = { row ->
                                when (row) {
                                    is BrowseSourceRow.Anime -> animeModel?.toggleSource(row.source)
                                    is BrowseSourceRow.Manga -> mangaModel?.toggleSource(row.source)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

private data class FilterSource(val row: BrowseSourceRow, val enabled: Boolean)

@Composable
private fun BrowseSourcesFilterContent(
    sources: List<FilterSource>,
    enabledLanguages: Set<String>,
    padding: PaddingValues,
    onToggleLanguage: (String) -> Unit,
    onToggleSource: (BrowseSourceRow) -> Unit,
) {
    val context = LocalContext.current
    val languages = sources.groupBy { it.row.language }
    val order = compareBy<String> { it !in enabledLanguages }
        .thenBy { it != "all" }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { LocaleHelper.getSourceDisplayName(it, context) }
        .thenBy { it }
    val rowOrder = compareBy<FilterSource> { !it.enabled }.thenComparator { first, second ->
        sourceNameOrder.compare(first.row, second.row)
    }

    LazyColumn(
        contentPadding = padding + PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(browseCardGap),
    ) {
        items(languages.keys.sortedWith(order), key = { it }) { language ->
            val enabled = language in enabledLanguages
            BrowseGroupCard {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .toggleable(value = enabled, role = Role.Switch) { onToggleLanguage(language) }
                            .heightIn(min = 64.dp).padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = LocaleHelper.getSourceDisplayName(language, context),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = enabled, onCheckedChange = null)
                    }
                    if (enabled) {
                        languages.getValue(language).sortedWith(rowOrder).forEach { source ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .toggleable(value = source.enabled, role = Role.Checkbox) {
                                        onToggleSource(source.row)
                                    }
                                    .heightIn(min = 52.dp).padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Checkbox(checked = source.enabled, onCheckedChange = null)
                                Text(source.row.name, modifier = Modifier.weight(1f))
                                Text(
                                    text = source.row.media.mediaLabel(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
