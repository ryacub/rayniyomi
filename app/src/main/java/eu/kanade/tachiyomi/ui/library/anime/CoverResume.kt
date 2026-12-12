package eu.kanade.tachiyomi.ui.library.anime

import tachiyomi.domain.items.episode.model.Episode

sealed interface CoverResume {
    data class OpenEpisode(val episode: Episode) : CoverResume
    data object OpenSeasons : CoverResume
    data object NoNext : CoverResume
}

fun coverResume(isSeasonParent: Boolean, next: Episode?): CoverResume = when {
    isSeasonParent -> CoverResume.OpenSeasons
    next != null -> CoverResume.OpenEpisode(next)
    else -> CoverResume.NoNext
}
