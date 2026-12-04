package eu.kanade.tachiyomi.ui.browse

import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

internal class BrowseLibraryChanges private constructor() {
    val writes = Mutex()
    private val nextToken = AtomicLong()
    private val pendingRemovals = ConcurrentHashMap<Long, Long>()

    fun token(): Long = nextToken.incrementAndGet()

    fun registerRemoval(id: Long, token: Long) {
        pendingRemovals[id] = token
    }

    fun closeRemoval(id: Long, token: Long) {
        pendingRemovals.remove(id, token)
    }

    fun hasPendingRemoval(id: Long): Boolean = pendingRemovals.containsKey(id)

    companion object {
        val anime = BrowseLibraryChanges()
        val manga = BrowseLibraryChanges()
    }
}
