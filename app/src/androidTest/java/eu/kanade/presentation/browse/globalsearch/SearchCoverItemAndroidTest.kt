package eu.kanade.presentation.browse.globalsearch

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.entries.EntryCover
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.i18n.MR

@RunWith(AndroidJUnit4::class)
class SearchCoverItemAndroidTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val inLibrary = InstrumentationRegistry.getInstrumentation().targetContext
        .stringResource(MR.strings.in_library)

    @Test
    fun animeCoverInLibraryReportsInLibraryState() {
        setCover(cover = AnimeCover(1L, 0L, true, null, 0L), isFavorite = true)

        coverNode().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, inLibrary))
    }

    @Test
    fun mangaCoverInLibraryReportsInLibraryState() {
        setCover(cover = MangaCover(1L, 0L, true, null, 0L), isFavorite = true)

        coverNode().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, inLibrary))
    }

    @Test
    fun animeCoverNotInLibraryReportsNoState() {
        setCover(cover = AnimeCover(1L, 0L, false, null, 0L), isFavorite = false)

        coverNode().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }

    @Test
    fun mangaCoverNotInLibraryReportsNoState() {
        setCover(cover = MangaCover(1L, 0L, false, null, 0L), isFavorite = false)

        coverNode().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }

    private fun setCover(cover: EntryCover, isFavorite: Boolean) {
        composeRule.setContent {
            MaterialTheme {
                SearchCoverItem(
                    title = TITLE,
                    cover = cover,
                    isFavorite = isFavorite,
                    onClick = {},
                    onLongClick = {},
                )
            }
        }
    }

    private fun coverNode() =
        composeRule.onNode(hasClickAction() and hasAnyDescendant(hasText(TITLE)), useUnmergedTree = true)

    private companion object {
        const val TITLE = "Frieren"
    }
}
