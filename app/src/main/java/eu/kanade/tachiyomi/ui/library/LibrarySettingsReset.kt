package eu.kanade.tachiyomi.ui.library

import tachiyomi.domain.library.service.LibraryPreferences

/**
 * Restores the display preferences that anime, manga and All libraries share
 * to their [LibraryPreferences] defaults. Column counts are per library, so each
 * screen model resets its own.
 */
internal fun LibraryPreferences.resetSharedDisplayPreferences() {
    displayMode().delete()
    libraryListSize().delete()
    downloadBadge().delete()
    unreadBadge().delete()
    localBadge().delete()
    languageBadge().delete()
    showContinueViewingButton().delete()
    categoryTabs().delete()
    categoryNumberOfItems().delete()
}
