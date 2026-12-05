package eu.kanade.tachiyomi.ui.browse.common.migration

import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

enum class MigrationCaller {
    MigrationSearch,
    SourceSearch,
    SeasonSelect,
    EntryDuplicate,
    HistoryDuplicate,
    BrowseSourceDuplicate,
}

sealed interface MigrationSuccessStep {
    data class ReplaceWithEntry(
        val media: MigrationMedia,
        val entryId: Long,
        val popIfEntryOnTop: Boolean,
    ) : MigrationSuccessStep

    data class OpenBrowseThenPush(val media: MigrationMedia, val entryId: Long) : MigrationSuccessStep

    data object DismissDialog : MigrationSuccessStep

    data class PushEntry(val media: MigrationMedia, val entryId: Long) : MigrationSuccessStep
}

fun migrationSuccessStep(
    caller: MigrationCaller,
    media: MigrationMedia,
    oldEntryId: Long,
    newEntryId: Long,
): MigrationSuccessStep = when (caller) {
    MigrationCaller.MigrationSearch ->
        MigrationSuccessStep.ReplaceWithEntry(media, newEntryId, popIfEntryOnTop = true)
    MigrationCaller.SourceSearch -> MigrationSuccessStep.OpenBrowseThenPush(media, newEntryId)
    MigrationCaller.SeasonSelect, MigrationCaller.BrowseSourceDuplicate -> MigrationSuccessStep.DismissDialog
    MigrationCaller.EntryDuplicate -> MigrationSuccessStep.ReplaceWithEntry(media, newEntryId, popIfEntryOnTop = false)
    MigrationCaller.HistoryDuplicate -> MigrationSuccessStep.ReplaceWithEntry(
        media,
        if (media == MigrationMedia.Anime) oldEntryId else newEntryId,
        popIfEntryOnTop = false,
    )
}

fun applyMigrationSuccess(
    step: MigrationSuccessStep,
    navigator: Navigator,
    scope: CoroutineScope,
    onDismissRequest: () -> Unit,
) {
    when (step) {
        is MigrationSuccessStep.ReplaceWithEntry -> {
            val screen = entryScreen(step.media, step.entryId)
            val lastItem = navigator.lastItem
            if (step.popIfEntryOnTop && lastItem.isEntryScreen(step.media)) {
                navigator.popUntil { navigator.items.contains(lastItem) }
                navigator.push(screen)
            } else {
                navigator.replace(screen)
            }
        }
        is MigrationSuccessStep.OpenBrowseThenPush -> scope.launch {
            navigator.popUntilRoot()
            HomeScreen.openTab(HomeScreen.Tab.Browse())
            navigator.push(entryScreen(step.media, step.entryId))
        }
        MigrationSuccessStep.DismissDialog -> onDismissRequest()
        is MigrationSuccessStep.PushEntry -> {
            onDismissRequest()
            navigator.push(entryScreen(step.media, step.entryId))
        }
    }
}

private fun entryScreen(media: MigrationMedia, id: Long): Screen = when (media) {
    MigrationMedia.Manga -> MangaScreen(id)
    MigrationMedia.Anime -> AnimeScreen(id)
}

private fun Screen.isEntryScreen(media: MigrationMedia): Boolean = when (media) {
    MigrationMedia.Manga -> this is MangaScreen
    MigrationMedia.Anime -> this is AnimeScreen
}
