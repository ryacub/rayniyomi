package eu.kanade.presentation.recovery

import android.app.Application
import android.graphics.Rect
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import eu.kanade.presentation.DefaultThemeCases
import eu.kanade.presentation.PaletteThemeCases
import eu.kanade.presentation.ThemeCase
import eu.kanade.presentation.ThemeScene
import eu.kanade.presentation.pixelBounds
import eu.kanade.presentation.textColorsIn
import eu.kanade.tachiyomi.ui.recovery.RecoveryMedia
import eu.kanade.tachiyomi.ui.recovery.RecoveryOriginal
import eu.kanade.tachiyomi.ui.recovery.RecoveryScreenModel
import eu.kanade.tachiyomi.ui.recovery.RecoveryScreenModel.Step
import eu.kanade.tachiyomi.ui.recovery.RecoverySourceOption
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.domain.recovery.model.RecoveryCandidate
import tachiyomi.domain.recovery.model.RecoveryEntry
import tachiyomi.domain.recovery.model.RecoveryState

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w840dp-h600dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RecoverySelectedRowColorsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `selected title row uses the paired color in the default theme`() = assertSelectedRow(DefaultThemeCases)

    @Test
    fun `selected title row uses the paired color in the Doom and Matrix palettes`() =
        assertSelectedRow(PaletteThemeCases)

    private fun assertSelectedRow(cases: List<ThemeCase>) {
        val scene = ThemeScene(composeRule)
        scene.start()
        cases.forEach { case ->
            scene.show(case) {
                RecoveryScreenContent(
                    state = reviewState,
                    media = RecoveryMedia.MANGA,
                    failedSourceName = null,
                    actions = actions,
                    hingeBounds = Rect(400, 0, 440, 600),
                )
            }
            val paired = scene.colors.onSecondaryContainer
            val selectedRow = composeRule.onNode(hasText("Title 1") and isSelected()).pixelBounds()
            assertEquals("$case selected row", listOf(paired, paired), composeRule.textColorsIn(selectedRow))
            val otherRow = composeRule.onNode(hasText("Title 2") and hasClickAction()).pixelBounds()
            assertEquals(
                "$case other row",
                listOf(scene.colors.onSurface, scene.colors.onSurfaceVariant),
                composeRule.textColorsIn(otherRow),
            )
        }
    }
}

private val reviewState = RecoveryScreenModel.State(
    step = Step.Review,
    originals = listOf(RecoveryOriginal(1, "Title 1", null, 1, seasons = false)),
    sources = listOf(RecoverySourceOption(20, "Source A", "en")),
    entries = listOf(
        entry(1, RecoveryState.NEEDS_REVIEW, listOf(RecoveryCandidate(20, "/m/1", "Title 1"))),
        entry(2, RecoveryState.UNSUPPORTED, emptyList()),
    ),
)

private fun entry(id: Long, state: RecoveryState, candidates: List<RecoveryCandidate>) = RecoveryEntry(
    id = id,
    sessionId = 1,
    originalId = id,
    selected = true,
    state = state,
    searchQuery = "Title $id",
    candidates = candidates,
    searchErrors = emptyMap(),
    choice = null,
    pairs = emptyList(),
    resultId = null,
    error = null,
    runToken = null,
)

private val actions = RecoveryActions(
    navigateUp = {},
    toggleOriginal = {},
    toggleSource = {},
    setKeepOriginal = {},
    findReplacements = {},
    choose = { _, _ -> },
    approve = {},
    skip = {},
    reopen = {},
    searchAgain = { _, _ -> },
    searchRemaining = {},
    apply = {},
    cancel = {},
    retryFailed = {},
    reviewUnresolved = {},
    startAnother = {},
    openTitle = {},
    migrateAlone = {},
)
