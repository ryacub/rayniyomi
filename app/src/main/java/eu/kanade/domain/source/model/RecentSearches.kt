package eu.kanade.domain.source.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class RecentSearch(
    val term: String,
    val count: Int,
    val lastUsed: Long,
)

object RecentSearches {

    const val MAX_STORED = 20
    const val MAX_SHOWN = 5

    private val json = Json { ignoreUnknownKeys = true }

    fun normalize(term: String): String = term.trim().lowercase()

    fun record(list: List<RecentSearch>, term: String, addCount: Boolean, now: Long): List<RecentSearch> {
        val trimmed = term.trim()
        if (trimmed.isEmpty()) return list

        val key = normalize(trimmed)
        val known = list.firstOrNull { normalize(it.term) == key }
        val saved = RecentSearch(
            term = trimmed,
            count = (known?.count ?: 0) + if (known == null || addCount) 1 else 0,
            lastUsed = now,
        )
        val others = list.filter { normalize(it.term) != key }
        if (others.size < MAX_STORED) return others + saved

        val dropped = others.minWith(compareBy({ it.count }, { it.lastUsed }))
        return others - dropped + saved
    }

    fun remove(list: List<RecentSearch>, term: String): List<RecentSearch> {
        val key = normalize(term)
        return list.filter { normalize(it.term) != key }
    }

    fun shown(list: List<RecentSearch>): List<RecentSearch> {
        return list.sortedWith(compareByDescending<RecentSearch> { it.count }.thenByDescending { it.lastUsed })
            .take(MAX_SHOWN)
    }

    fun serialize(list: List<RecentSearch>): String = json.encodeToString(list)

    fun deserialize(value: String): List<RecentSearch> = json.decodeFromString(value)
}
