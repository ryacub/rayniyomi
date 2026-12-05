package eu.kanade.tachiyomi.data.migration

sealed interface MigrationResult {
    data object Success : MigrationResult

    data class Failure(val message: String) : MigrationResult
}

data class LinkMove(val otherId: Long)
