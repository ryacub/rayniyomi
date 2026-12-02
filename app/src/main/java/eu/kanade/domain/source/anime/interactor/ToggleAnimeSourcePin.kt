package eu.kanade.domain.source.anime.interactor

import eu.kanade.domain.source.service.SourcePreferences
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.source.anime.model.AnimeSource

class ToggleAnimeSourcePin(
    private val preferences: SourcePreferences,
) {

    fun await(source: AnimeSource, pinned: Boolean? = null) {
        val key = source.id.toString()
        preferences.pinnedAnimeSources().getAndSet { sources ->
            if (pinned ?: (key !in sources)) sources + key else sources - key
        }
    }
}
