package tachiyomi.domain.library.model

import tachiyomi.core.common.preference.Preference

sealed interface LibraryDisplayMode {

    val preferenceKey: String

    data object CompactGrid : LibraryDisplayMode {
        override val preferenceKey: String = "COMPACT_GRID"
    }

    data object ComfortableGrid : LibraryDisplayMode {
        override val preferenceKey: String = "COMFORTABLE_GRID"
    }

    data object List : LibraryDisplayMode {
        override val preferenceKey: String = "LIST"
    }

    data object CoverOnlyGrid : LibraryDisplayMode {
        override val preferenceKey: String = "COVER_ONLY_GRID"
    }

    data object CardGrid : LibraryDisplayMode {
        override val preferenceKey: String = "CARD_GRID"
    }

    object Serializer {
        fun deserialize(serialized: String): LibraryDisplayMode {
            return Companion.deserialize(serialized)
        }

        fun serialize(value: LibraryDisplayMode): String {
            return value.serialize()
        }
    }

    companion object {
        val values by lazy { setOf(CompactGrid, ComfortableGrid, List, CoverOnlyGrid, CardGrid) }
        val default: LibraryDisplayMode get() = CompactGrid

        fun fromPreferenceKey(preferenceKey: String): LibraryDisplayMode {
            return values.find { it.preferenceKey == preferenceKey } ?: default
        }

        fun deserialize(serialized: String): LibraryDisplayMode {
            return fromPreferenceKey(serialized)
        }
    }

    fun serialize(): String {
        return preferenceKey
    }
}

fun legacyDisplayMode(mode: LibraryDisplayMode): LibraryDisplayMode {
    return if (mode == LibraryDisplayMode.CardGrid) LibraryDisplayMode.ComfortableGrid else mode
}

fun shownDisplayMode(preference: Preference<LibraryDisplayMode>, newUi: Boolean): LibraryDisplayMode {
    return if (newUi) newUiDisplayMode(preference) else legacyDisplayMode(preference.get())
}

fun newUiDisplayMode(preference: Preference<LibraryDisplayMode>): LibraryDisplayMode {
    return if (preference.isSet()) preference.get() else LibraryDisplayMode.CardGrid
}
