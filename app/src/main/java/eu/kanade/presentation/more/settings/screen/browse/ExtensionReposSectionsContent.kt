package eu.kanade.presentation.more.settings.screen.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.screen.browse.components.ExtensionRepoAddDialog
import eu.kanade.presentation.more.settings.screen.browse.components.ExtensionRepoConfirmDialog
import eu.kanade.presentation.more.settings.screen.browse.components.ExtensionRepoConflictDialog
import eu.kanade.presentation.more.settings.screen.browse.components.ExtensionRepoDeleteDialog
import eu.kanade.presentation.more.settings.screen.browse.components.ExtensionRepoListItem
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.util.system.openInBrowser
import eu.kanade.tachiyomi.util.system.toast
import mihon.domain.extensionrepo.model.ExtensionRepo
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.plus

@Composable
internal fun ExtensionReposSectionsContent(
    media: BrowseMedia,
    url: String?,
    animeModel: ExtensionReposScreenModel,
    mangaModel: ExtensionReposScreenModel,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.currentOrThrow
    val animeState by animeModel.state.collectAsStateWithLifecycle()
    val mangaState by mangaModel.state.collectAsStateWithLifecycle()
    val sections = reposSectionsFor(media)
    var addMedia by rememberSaveable { mutableStateOf<BrowseMedia?>(null) }
    var addUrl by rememberSaveable { mutableStateOf("") }
    var addErrorId by rememberSaveable { mutableStateOf<Int?>(null) }

    fun modelFor(section: BrowseMedia) = if (section == BrowseMedia.ANIME) animeModel else mangaModel

    fun stateFor(section: BrowseMedia) = if (section == BrowseMedia.ANIME) animeState else mangaState

    fun closeAddDialog() {
        addMedia = null
        addUrl = ""
        addErrorId = null
    }

    fun onEvent(source: BrowseMedia, event: RepoEvent) {
        if (addMedia != source) {
            if (event is RepoEvent.LocalizedMessage) context.toast(event.stringRes)
            return
        }
        when (val outcome = addRepoOutcome(event)) {
            AddRepoOutcome.Close -> closeAddDialog()
            is AddRepoOutcome.ShowError -> addErrorId = outcome.stringRes.resourceId
        }
    }

    var confirmRequested by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(url) {
        if (url == null || confirmRequested) return@LaunchedEffect
        confirmRequested = true
        modelFor(addRepoDefaultMedia(media)).showDialog(RepoDialog.Confirm(url))
    }
    LaunchedEffect(animeModel) { animeModel.events.collect { onEvent(BrowseMedia.ANIME, it) } }
    LaunchedEffect(mangaModel) { mangaModel.events.collect { onEvent(BrowseMedia.MANGA, it) } }

    val conflictOpen = (stateFor(addMedia ?: BrowseMedia.ANIME) as? RepoScreenState.Success)?.dialog is
        RepoDialog.Conflict
    LaunchedEffect(conflictOpen) {
        if (conflictOpen && addMedia != null) closeAddDialog()
    }

    val listState = rememberLazyListState()
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.label_extension_repos),
                navigateUp = navigator::pop,
                scrollBehavior = scrollBehavior,
                actions = {
                    IconButton(onClick = { sections.forEach { modelFor(it).refreshRepos() } }) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(MR.strings.action_webview_refresh),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            val addRepoLabel = stringResource(MR.strings.action_add_repo)
            ExtendedFloatingActionButton(
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = addRepoLabel },
                text = { Text(addRepoLabel) },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                onClick = { addMedia = addRepoDefaultMedia(media) },
                shape = RoundedCornerShape(16.dp),
            )
        },
    ) { contentPadding ->
        LazyColumn(
            state = listState,
            contentPadding = contentPadding + PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            sections.forEach { section ->
                repoSection(
                    section = section,
                    state = stateFor(section),
                    onOpenWebsite = { context.openInBrowser(it.website) },
                    onDelete = { modelFor(section).showDialog(RepoDialog.Delete(it)) },
                )
            }
        }
    }

    listOf(BrowseMedia.ANIME, BrowseMedia.MANGA).forEach { section ->
        RepoDialogs(model = modelFor(section), state = stateFor(section))
    }

    addMedia?.let { selected ->
        val repos = (stateFor(selected) as? RepoScreenState.Success)?.repos.orEmpty()
        val exists = repos.any { it.baseUrl == addUrl }
        ExtensionRepoAddDialog(
            media = selected,
            url = addUrl,
            error = if (exists) MR.strings.error_repo_exists else addErrorId?.let(::StringResource),
            onMediaChange = {
                addMedia = it
                addErrorId = null
            },
            onUrlChange = {
                addUrl = it
                addErrorId = null
            },
            onAdd = { modelFor(selected).createRepo(addUrl) },
            onDismissRequest = ::closeAddDialog,
        )
    }
}

private fun LazyListScope.repoSection(
    section: BrowseMedia,
    state: RepoScreenState,
    onOpenWebsite: (ExtensionRepo) -> Unit,
    onDelete: (String) -> Unit,
) {
    item(key = "header-$section") {
        Text(
            text = stringResource(
                if (section == BrowseMedia.ANIME) AYMR.strings.browse_anime_repos else AYMR.strings.browse_manga_repos,
            ).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )
    }
    when (state) {
        is RepoScreenState.Loading -> item(key = "loading-$section") {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is RepoScreenState.Success -> if (state.isEmpty) {
            item(key = "empty-$section") {
                Text(
                    text = stringResource(MR.strings.information_empty_repos),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        } else {
            items(state.repos.toList(), key = { "$section-${it.baseUrl}" }) { repo ->
                ExtensionRepoListItem(
                    repo = repo,
                    onOpenWebsite = { onOpenWebsite(repo) },
                    onDelete = { onDelete(repo.baseUrl) },
                )
            }
        }
    }
}

@Composable
private fun RepoDialogs(model: ExtensionReposScreenModel, state: RepoScreenState) {
    val success = state as? RepoScreenState.Success ?: return
    when (val dialog = success.dialog) {
        null, RepoDialog.Create -> Unit
        is RepoDialog.Delete -> ExtensionRepoDeleteDialog(
            onDismissRequest = model::dismissDialog,
            onDelete = { model.deleteRepo(dialog.repo) },
            repo = dialog.repo,
        )
        is RepoDialog.Conflict -> ExtensionRepoConflictDialog(
            onDismissRequest = model::dismissDialog,
            onMigrate = { model.replaceRepo(dialog.newRepo) },
            oldRepo = dialog.oldRepo,
            newRepo = dialog.newRepo,
        )
        is RepoDialog.Confirm -> ExtensionRepoConfirmDialog(
            onDismissRequest = model::dismissDialog,
            onCreate = { model.createRepo(dialog.url) },
            repo = dialog.url,
        )
    }
}
