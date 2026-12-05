package eu.kanade.tachiyomi.ui.browse.manga.migration.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.manga.model.hasCustomCover
import eu.kanade.domain.source.manga.interactor.UpdateMangaFromRemote
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.migration.MangaMigrationRequest
import eu.kanade.tachiyomi.data.migration.MangaMigrator
import eu.kanade.tachiyomi.data.migration.MigrationJobScheduler
import eu.kanade.tachiyomi.data.migration.MigrationJobState
import eu.kanade.tachiyomi.data.migration.MigrationNotifier
import eu.kanade.tachiyomi.data.migration.MigrationResult
import eu.kanade.tachiyomi.data.track.EnhancedMangaTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.ui.browse.manga.migration.MangaMigrationFlags
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.entries.manga.repository.MangaSourceLinkRepository
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.interactor.UpdateChapter
import tachiyomi.domain.items.chapter.model.toChapterUpdate
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.domain.track.manga.interactor.InsertMangaTrack
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import java.time.Instant

@Composable
internal fun MigrateMangaDialog(
    oldManga: Manga,
    newManga: Manga,
    screenModel: MigrateMangaDialogScreenModel,
    onDismissRequest: () -> Unit,
    onClickTitle: () -> Unit,
    onPopScreen: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val state by screenModel.state.collectAsStateWithLifecycle()

    val flags = remember { MangaMigrationFlags.getFlags(oldManga, screenModel.migrateFlags.get()) }
    val selectedFlags = remember { flags.map { it.isDefaultSelected }.toMutableStateList() }

    fun migrate(replace: Boolean) {
        scope.launchIO {
            val migrated = screenModel.migrateManga(
                oldManga,
                newManga,
                replace,
                MangaMigrationFlags.getSelectedFlagsBitMap(selectedFlags, flags),
                MangaMigrationFlags.savedFlagsBitMap(
                    screenModel.migrateFlags.get(),
                    MangaMigrationFlags.getSelectedFlagsBitMap(selectedFlags, flags),
                    flags,
                ),
            )
            withUIContext {
                if (migrated) onPopScreen() else context.toast(AYMR.strings.migration_failed)
            }
        }
    }

    if (state.isMigrating) {
        LoadingScreen(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.7f)),
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            title = {
                Text(text = stringResource(MR.strings.migration_dialog_what_to_include))
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    flags.forEachIndexed { index, flag ->
                        LabeledCheckbox(
                            label = stringResource(flag.titleId),
                            checked = selectedFlags[index],
                            onCheckedChange = { selectedFlags[index] = it },
                        )
                    }
                }
            },
            confirmButton = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                ) {
                    TextButton(
                        onClick = {
                            onDismissRequest()
                            onClickTitle()
                        },
                    ) {
                        Text(text = stringResource(AYMR.strings.action_show_manga))
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    TextButton(onClick = { migrate(replace = false) }) {
                        Text(text = stringResource(MR.strings.copy))
                    }
                    TextButton(onClick = { migrate(replace = true) }) {
                        Text(text = stringResource(MR.strings.migrate))
                    }
                }
            },
        )
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
internal class MigrateMangaDialogScreenModel(
    private val migrator: MangaMigrator,
    private val scheduler: MigrationJobScheduler,
    private val notifier: MigrationNotifier,
    private val sourceLinkRepository: MangaSourceLinkRepository,
    private val preferenceStore: PreferenceStore,
) : StateViewModel<MigrateMangaDialogScreenModel.State>(State()) {

    val migrateFlags: Preference<Int> by lazy {
        preferenceStore.getInt("migrate_flags", Int.MAX_VALUE)
    }

    suspend fun migrateManga(
        oldManga: Manga,
        newManga: Manga,
        replace: Boolean,
        flags: Int,
        savedFlags: Int,
    ): Boolean {
        migrateFlags.set(savedFlags)

        mutableState.update { it.copy(isMigrating = true) }

        val result = migrator.migrate(
            MangaMigrationRequest(
                oldId = oldManga.id,
                newId = newManga.id,
                replace = replace,
                flags = flags,
                oldDateAdded = oldManga.dateAdded,
                oldChapterFlags = oldManga.chapterFlags,
                oldViewerFlags = oldManga.viewerFlags,
                newDateAdded = if (replace) oldManga.dateAdded else Instant.now().toEpochMilli(),
                link = null,
            ),
        )
        val migrated = result is MigrationResult.Success
        if (!migrated) mutableState.update { it.copy(isMigrating = false) }
        return migrated
    }

    val events: Flow<Event> = emptyFlow()

    fun open(old: Manga, new: Manga) = Unit

    fun close() = Unit

    sealed interface Event {
        data object Succeeded : Event
    }

    @Immutable
    data class State(
        val isMigrating: Boolean = false,
        val job: MigrationJobState? = null,
        val refused: Boolean = false,
        val failed: Boolean = false,
        val hasLink: Boolean = false,
    )
}
