package eu.kanade.tachiyomi.ui.library.all

import eu.kanade.presentation.library.components.CardProgress
import eu.kanade.presentation.library.components.LibraryCardModel
import eu.kanade.presentation.library.components.LibraryPillText
import eu.kanade.presentation.library.components.PillMedia
import tachiyomi.domain.entries.anime.model.AnimeCover

data class CardOptions(
    val showUnread: Boolean,
    val showDownloads: Boolean,
    val showLocal: Boolean,
    val showLanguage: Boolean,
    val showContinue: Boolean,
)

fun AllLibraryItem.toCardModel(options: CardOptions, sourceName: String): LibraryCardModel {
    return LibraryCardModel(
        coverData = AnimeCover(0, 0, false, null, 0),
        title = "",
        media = PillMedia.ANIME,
        pill = LibraryPillText(null, null),
        startedCount = null,
        author = null,
        source = "",
        progress = CardProgress.Complete,
        progressFraction = 0f,
        isDownloaded = false,
        isLocal = false,
        language = "",
        showContinue = false,
    )
}
