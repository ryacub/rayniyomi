package eu.kanade.domain.source.manga.interactor

import eu.kanade.domain.source.service.SourcePreferences
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.source.manga.model.Source

class ToggleMangaSourcePin(
    private val preferences: SourcePreferences,
) {

    fun await(source: Source, pinned: Boolean? = null) {
        val key = source.id.toString()
        preferences.pinnedMangaSources().getAndSet { sources ->
            if (pinned ?: (key !in sources)) sources + key else sources - key
        }
    }
}
