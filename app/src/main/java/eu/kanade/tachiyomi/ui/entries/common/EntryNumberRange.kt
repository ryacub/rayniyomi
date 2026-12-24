package eu.kanade.tachiyomi.ui.entries.common

import androidx.compose.runtime.Immutable

@Immutable
data class EntryNumberRange(val from: Int?, val to: Int?) {
    operator fun contains(number: Double): Boolean =
        number >= 0.0 && (from == null || number >= from) && (to == null || number < to + 1.0)

    companion object {
        fun of(from: Int?, to: Int?): EntryNumberRange? = when {
            from == null && to == null -> null
            from != null && to != null && from > to -> EntryNumberRange(to, from)
            else -> EntryNumberRange(from, to)
        }
    }
}
