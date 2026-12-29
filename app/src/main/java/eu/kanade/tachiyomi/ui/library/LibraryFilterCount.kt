package eu.kanade.tachiyomi.ui.library

import tachiyomi.core.common.preference.TriState

internal fun libraryFilterCount(
    downloadedOnly: Boolean,
    downloaded: TriState,
    filters: List<TriState>,
    trackedFilters: Collection<TriState>,
): Int {
    return (if (downloadedOnly || downloaded != TriState.DISABLED) 1 else 0) +
        filters.count { it != TriState.DISABLED } +
        trackedFilters.count { it != TriState.DISABLED }
}
