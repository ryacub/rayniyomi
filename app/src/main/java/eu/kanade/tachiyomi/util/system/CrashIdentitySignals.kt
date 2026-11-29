@file:Suppress("ktlint:standard:filename")

package eu.kanade.tachiyomi.util.system

private const val MAX_STORED_IDS = 10

data class CrashIdentityResult(
    val identityChanged: Boolean,
    val androidIdCount: Int,
    val userIsMonkey: Boolean,
    val firebaseTestLab: Boolean,
    val updatedIds: List<String>,
)

fun crashIdentitySignals(
    storedIds: List<String>,
    currentAndroidId: String?,
    isUserAMonkey: Boolean,
    testLabSetting: String?,
): CrashIdentityResult {
    val identityChanged = currentAndroidId != null &&
        storedIds.isNotEmpty() &&
        storedIds.last() != currentAndroidId
    val updatedIds = when {
        currentAndroidId == null -> storedIds
        storedIds.lastOrNull() == currentAndroidId -> storedIds
        else -> (storedIds + currentAndroidId).takeLast(MAX_STORED_IDS)
    }
    return CrashIdentityResult(
        identityChanged = identityChanged,
        androidIdCount = updatedIds.distinct().size,
        userIsMonkey = isUserAMonkey,
        firebaseTestLab = testLabSetting == "true",
        updatedIds = updatedIds,
    )
}
