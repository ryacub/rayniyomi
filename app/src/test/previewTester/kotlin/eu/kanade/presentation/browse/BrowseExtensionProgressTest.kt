package eu.kanade.presentation.browse

import android.animation.ValueAnimator
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.View
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.countOf
import eu.kanade.presentation.pixelBounds
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.theme.accentTextOn
import eu.kanade.presentation.toBitmap
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionActions
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionGroups
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionKind
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionMove
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionRow
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionUiModel
import eu.kanade.tachiyomi.ui.reader.viewer.pager.liveAnimatorDurationScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w320dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BrowseExtensionProgressTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val opened = mutableListOf<String>()
    private val longPressed = mutableListOf<String>()
    private val acted = mutableListOf<String>()
    private val cancelled = mutableListOf<String>()
    private val retried = mutableListOf<String>()
    private val dismissed = mutableListOf<String>()
    private var installStep by mutableStateOf(InstallStep.Idle)
    private var changedGroups by mutableStateOf<BrowseExtensionGroups?>(null)
    private var fontScale by mutableFloatStateOf(1f)
    private var direction by mutableStateOf(LayoutDirection.Ltr)
    private lateinit var colors: ColorScheme
    private lateinit var view: View

    @Before
    fun animationsOn() {
        setAnimatorScale(1f)
    }

    @Test
    fun `each running step shows its word and Cancel and no progress bar`() {
        show()

        RUNNING_STEPS.forEach { (step, word) ->
            setStep(step)

            val progressBars = composeRule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
                .fetchSemanticsNodes()
            assertTrue("a progress bar exists", progressBars.isEmpty())
            texts(word).assertCountEquals(2)
            described(MR.strings.action_cancel).assertCountEquals(2)
        }
    }

    @Test
    fun `the cross cancels in each running step`() {
        show()

        RUNNING_STEPS.forEach { (step, _) ->
            setStep(step)
            cancelled.clear()

            repeat(2) { described(MR.strings.action_cancel)[it].performTouchInput { click() } }
            composeRule.waitForIdle()

            assertEquals(listOf(UPDATABLE, INSTALLABLE), cancelled)
        }
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun `a finished row ignores a tap and a long press`() {
        installStep = InstallStep.Installed
        show()

        val finished = described(MR.strings.ext_installed)
        assertEquals("no node with content description Installed", 2, finished.fetchSemanticsNodes().size)
        composeRule.onAllNodesWithText("1.0", substring = true).assertCountEquals(2)
        button(MR.strings.ext_update).assertDoesNotExist()
        button(MR.strings.ext_install).assertDoesNotExist()
        repeat(2) {
            finished[it].performTouchInput { click() }
            finished[it].performTouchInput { longClick() }
        }
        listOf(UPDATABLE, INSTALLABLE).forEach { name ->
            composeRule.onNodeWithText(name).performTouchInput { click() }
            composeRule.onNodeWithText(name).performTouchInput { longClick() }
        }
        composeRule.waitForIdle()

        val calls = opened + longPressed + acted + cancelled + retried + dismissed
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun `the ring cross and check mark use the accent text color`() {
        show()

        listOf(
            InstallStep.Downloading to MR.strings.action_cancel,
            InstallStep.Installed to MR.strings.ext_installed,
        ).forEach { (step, description) ->
            setStep(step)
            val bitmap = bitmap()
            val color = accentColor()

            repeat(2) { index ->
                val button = described(description)[index].pixelBounds()
                val center = bitmap.countOf(color, button.centeredSquare(18))
                val ring = bitmap.countOf(color, button.centeredSquare(32)) - center

                assertTrue("no accent pixel in the center at $step", center > 0)
                assertTrue("no accent pixel in the ring at $step", ring > 0)
            }
        }
    }

    @Test
    fun `rows keep one height in every state except Error`() {
        show()

        assertRowsStayInPlace()
    }

    // On a narrow screen the version line can wrap at this text size, and that also changes the height.
    @Test
    @Config(qualifiers = "w411dp-h891dp-xhdpi")
    fun `at 115 percent text rows keep one height in every state except Error`() {
        show(fontScale = 1.15f)

        assertRowsStayInPlace()
    }

    @Test
    fun `at 200 percent text the step is not cut off and the ring is round`() {
        show(fontScale = 2f)

        RUNNING_STEPS.forEach { (step, word) ->
            setStep(step)

            repeat(2) { index ->
                val layout = textLayout(composeRule.onAllNodesWithText(word.text(), useUnmergedTree = true)[index])
                assertFalse("the step is cut off", layout.didOverflowHeight)
                repeat(layout.lineCount) { line ->
                    val lineWidth = layout.multiParagraph.getLineWidth(line)
                    assertTrue("line $line of the step is cut off", lineWidth <= layout.size.width + 1f)
                }
            }
            val bitmap = bitmap()
            repeat(2) { index ->
                val fill = bitmap.boundsOf(fillColor(), described(MR.strings.action_cancel)[index].pixelBounds())
                val expected = with(composeRule.density) { 36.dp.toPx() }
                assertEquals("fill width", expected, fill.width().toFloat(), 1f)
                assertEquals("fill height", expected, fill.height().toFloat(), 1f)
            }
        }
    }

    @Test
    fun `a tap 4 dp above the visible ring cancels`() {
        installStep = InstallStep.Downloading
        show()

        repeat(2) { index ->
            val cancel = described(MR.strings.action_cancel)[index]
            cancel.assertHeightIsEqualTo(48.dp)
            cancel.performTouchInput { click(Offset(centerX, 2.dp.toPx())) }
        }
        composeRule.waitForIdle()

        assertEquals(listOf(UPDATABLE, INSTALLABLE), cancelled)
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun `retry brings the ring back`() {
        installStep = InstallStep.Error
        show()

        described(MR.strings.action_close).assertCountEquals(2)
        described(MR.strings.action_retry).assertCountEquals(2)
        repeat(2) { described(MR.strings.action_retry)[it].performTouchInput { click() } }
        composeRule.waitForIdle()
        assertEquals(listOf(UPDATABLE, INSTALLABLE), retried)

        setStep(InstallStep.Downloading)

        described(MR.strings.action_cancel).assertCountEquals(2)
    }

    @Test
    fun `the button shrinks to the ring in 200 ms`() {
        composeRule.mainClock.autoAdvance = false
        show()
        val ring = with(composeRule.density) { 36.dp.toPx() }
        val touchTarget = with(composeRule.density) { 48.dp.toPx() }
        val labelWidth = button(MR.strings.ext_update).fetchSemanticsNode().size.width
        assertTrue("the label is not wider than the touch target", labelWidth > touchTarget)

        changeStep(InstallStep.Downloading)
        composeRule.mainClock.advanceTimeBy(100)
        val midway = visibleButtonWidth()
        assertTrue("width $midway at 100 ms", midway > ring + 1f && midway < labelWidth - 1f)

        composeRule.mainClock.advanceTimeBy(150)
        assertEquals(ring, visibleButtonWidth(), 1f)
        val settled = described(MR.strings.action_cancel)[0].fetchSemanticsNode().size.width
        assertEquals(touchTarget, settled.toFloat(), 0.5f)
    }

    @Test
    fun `the ring stays closed while it fades back to the button`() {
        composeRule.mainClock.autoAdvance = false
        installStep = InstallStep.Installed
        show()
        composeRule.mainClock.advanceTimeBy(500)

        changeStep(InstallStep.Idle)
        composeRule.mainClock.advanceTimeBy(50)

        val button = button(MR.strings.ext_update).pixelBounds()
        // The upper left of the ring. An arc that opens again leaves it empty, and the label does not reach it.
        val offset = with(composeRule.density) { 10.5.dp.roundToPx() }
        val x = button.centerX() - offset
        val y = button.centerY() - offset
        assertEquals("the ring opened", 0, bitmap().countOf(fillColor(), Rect(x - 1, y - 1, x + 1, y + 1)))
    }

    @Test
    fun `the arc turns only with animations on`() {
        composeRule.mainClock.autoAdvance = false
        installStep = InstallStep.Downloading
        show()
        composeRule.mainClock.advanceTimeBy(500)
        val turning = bitmap()
        composeRule.mainClock.advanceTimeBy(137)
        assertFalse("the arc does not turn", turning.sameAs(bitmap()))

        setAnimatorScale(0f)
        changeStep(InstallStep.Idle)
        composeRule.mainClock.advanceTimeBy(500)
        changeStep(InstallStep.Downloading)
        composeRule.mainClock.advanceTimeBy(500)
        val still = bitmap()
        composeRule.mainClock.advanceTimeBy(137)
        assertTrue("the arc turns with animations off", still.sameAs(bitmap()))
    }

    @Test
    fun `with animations off the ring and check mark show at once`() {
        setAnimatorScale(0f)
        composeRule.mainClock.autoAdvance = false
        show()

        listOf(InstallStep.Downloading, InstallStep.Installed).forEach { step ->
            changeStep(step)
            composeRule.mainClock.advanceTimeByFrame()
            val atOnce = bitmap()
            val isClosed = step == InstallStep.Installed
            val label = if (isClosed) MR.strings.ext_installed else MR.strings.action_cancel
            val button = described(label)[0].pixelBounds()
            val ring = with(composeRule.density) { 36.dp.toPx() }
            assertEquals("no ring at $step", ring, atOnce.boundsOf(fillColor(), button).width().toFloat(), 1f)
            val offset = with(composeRule.density) { 10.5.dp.roundToPx() }
            val x = button.centerX() - offset
            val y = button.centerY() - offset
            val open = atOnce.countOf(fillColor(), Rect(x - 1, y - 1, x + 1, y + 1)) > 0
            assertEquals("ring closed at $step", isClosed, !open)
            composeRule.mainClock.advanceTimeBy(500)

            assertTrue("$step still changes after two frames", atOnce.sameAs(bitmap()))
        }
    }

    @Test
    fun `a leaving row closes while the new row opens`() {
        composeRule.mainClock.autoAdvance = false
        installStep = InstallStep.Installed
        show()
        composeRule.mainClock.advanceTimeBy(500)
        val full = with(composeRule.density) { 64.dp.toPx() }
        assertEquals(full, shownHeight(UPDATABLE), 1f)

        changeGroups(movedGroups())
        composeRule.mainClock.advanceTimeBy(80)

        val closing = shownHeight(UPDATABLE)
        val opening = shownHeight(FRESH)
        assertTrue("the old row is $closing px high at 80 ms", closing > 0f && closing < full)
        assertTrue("the new row is $opening px high at 80 ms", opening > 0f && opening < full)
        composeRule.mainClock.advanceTimeBy(240)
        composeRule.onNodeWithText(UPDATABLE).assertDoesNotExist()
        assertEquals(full, shownHeight(FRESH), 1f)
    }

    @Test
    fun `a new row keeps opening when the move ends`() {
        composeRule.mainClock.autoAdvance = false
        installStep = InstallStep.Installed
        show()
        changeGroups(movedGroups())
        composeRule.mainClock.advanceTimeBy(60)
        val before = shownHeight(FRESH)

        changeGroups(groups().copy(updates = emptyList(), installed = listOf(fresh())))

        val after = shownHeight(FRESH)
        val full = with(composeRule.density) { 64.dp.toPx() }
        assertTrue("the row went from $before to $after px", after >= before && after < full)
    }

    @Test
    fun `with animations off the row is in its new group at once`() {
        setAnimatorScale(0f)
        composeRule.mainClock.autoAdvance = false
        installStep = InstallStep.Installed
        show()
        composeRule.mainClock.advanceTimeBy(500)

        val leaving = installable().withMove(BrowseExtensionMove.LEAVING)
        changeGroups(movedGroups().copy(available = listOf("en" to listOf(leaving))))
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithText(UPDATABLE).assertDoesNotExist()
        composeRule.onNodeWithText(
            context.pluralStringResource(AYMR.plurals.browse_updates_pending, 1, 1),
        ).assertDoesNotExist()
        composeRule.onNodeWithText(INSTALLABLE).assertDoesNotExist()
        composeRule.onNodeWithText("Available ·", substring = true, ignoreCase = true).assertDoesNotExist()
        assertEquals(with(composeRule.density) { 64.dp.toPx() }, shownHeight(FRESH), 1f)
    }

    @Test
    fun `a search change removes a row at once`() {
        composeRule.mainClock.autoAdvance = false
        show()
        composeRule.mainClock.advanceTimeBy(500)

        changeGroups(groups().copy(updates = emptyList()))
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithText(UPDATABLE).assertDoesNotExist()
    }

    @Test
    fun `a row that never moved has no layout around it`() {
        show()

        val pending = context.pluralStringResource(AYMR.plurals.browse_updates_pending, 1, 1)
        val card = composeRule.onNodeWithText(pending).fetchSemanticsNode().layoutInfo.parentInfo?.parentInfo
        val row = composeRule.onNodeWithText(UPDATABLE).fetchSemanticsNode().layoutInfo
        assertSame("a layout is between the card and the row", card, row.parentInfo)
    }

    @Test
    fun `a button that never ran has no animation layouts`() {
        show()

        listOf(MR.strings.ext_update, MR.strings.ext_install).forEach { label ->
            val text = composeRule.onNodeWithText(label.text(), useUnmergedTree = true).fetchSemanticsNode().layoutInfo
            val target = button(label).fetchSemanticsNode().layoutInfo
            assertSame("more than the fill is between the button and its label", target, text.parentInfo?.parentInfo)
        }
    }

    @Test
    fun `Update all and the filled row buttons end on one line`() {
        changedGroups = groups().copy(needsAction = listOf(untrusted()), installed = listOf(fresh()))
        show()

        inEachLayout { layout ->
            listOf(
                MR.strings.ext_update_all,
                MR.strings.ext_update,
                MR.strings.ext_install,
                MR.strings.ext_trust,
            ).forEach { label ->
                assertEndGap("${label.text()}, $layout", 12, button(label).pixelBounds())
            }
            val gear = composeRule.onNodeWithContentDescription(
                MR.strings.action_settings.text(),
                useUnmergedTree = true,
            )
            assertEndGap("gear, $layout", 16, gear.pixelBounds())
        }
    }

    @Test
    fun `the text ends 8 dp before a filled button and 12 dp before an icon button`() {
        show()

        inEachLayout { layout ->
            listOf(InstallStep.Idle, InstallStep.Downloading, InstallStep.Installed).forEach { step ->
                composeRule.runOnIdle {
                    installStep = step
                    changedGroups = longNamedGroups()
                }
                composeRule.waitForIdle()

                assertTextGap("Update at $step, $layout", 8, LONG_UPDATE, stepButton(step, 0))
                if (step == InstallStep.Idle) {
                    // The web view icon is before Install. It is 24 dp wide in a 48 dp touch target.
                    val webView = icon(MR.strings.action_open_in_web_view)
                    assertTextGap("web view icon, $layout", 8 + 12, LONG_INSTALL, webView)
                } else {
                    assertTextGap("Install at $step, $layout", 8, LONG_INSTALL, stepButton(step, 1))
                }
                assertTextGap("Trust, $layout", 8, LONG_VERSION, button(MR.strings.ext_trust))
                assertTextGap("gear, $layout", 12 + 12, LONG_INSTALLED, icon(MR.strings.action_settings))
            }
        }
    }

    @Test
    fun `Update all looks like Update`() {
        show()

        inEachLayout { layout ->
            val all = button(MR.strings.ext_update_all)
            val update = button(MR.strings.ext_update)
            val bitmap = bitmap()

            assertEquals("visible height, $layout", bitmap.pillHeight(update), bitmap.pillHeight(all), 1f)
            all.assertHeightIsEqualTo(48.dp)
            assertTrue("no Update tint, $layout", bitmap.countOf(fillColor(), all.pixelBounds()) > 0)
            assertEquals("text, $layout", textLayout(update).layoutInput.style, textLayout(all).layoutInput.style)
        }
    }

    @Test
    fun `a button keeps its end edge when a step starts and ends`() {
        show()

        inEachLayout { layout ->
            listOf(InstallStep.Idle, InstallStep.Downloading, InstallStep.Installed).forEach { step ->
                setStep(step)

                repeat(2) { index ->
                    val target = stepButton(step, index).pixelBounds()
                    val visible = bitmap().boundsOf(fillColor(), target)
                    assertEndGap("button $index at $step, $layout", 12, target)
                    // The 36 dp ring is in the center of its 48 dp touch target.
                    assertEndGap("fill $index at $step, $layout", if (step == InstallStep.Idle) 12 else 18, visible)
                }
            }
        }
    }

    @Test
    fun `the last update closes its card in small steps`() {
        assertSlides(
            moving = groups().copy(updates = listOf(updatable().withMove(BrowseExtensionMove.LEAVING))),
            end = groups().copy(updates = emptyList()),
        )
    }

    @Test
    fun `the last available row closes its group in small steps`() {
        val leaving = installable().withMove(BrowseExtensionMove.LEAVING)
        assertSlides(
            moving = groups().copy(available = listOf("en" to listOf(leaving))),
            end = groups().copy(available = emptyList()),
        )
    }

    @Test
    fun `the first installed row opens its group in small steps`() {
        assertSlides(
            moving = groups().copy(installed = listOf(fresh().withMove(BrowseExtensionMove.ENTERING))),
            end = groups().copy(installed = listOf(fresh())),
        )
    }

    @Test
    fun `the first row that needs action opens its group in small steps`() {
        assertSlides(
            moving = groups().copy(needsAction = listOf(untrusted().withMove(BrowseExtensionMove.ENTERING))),
            end = groups().copy(needsAction = listOf(untrusted())),
        )
    }

    @Test
    fun `with animations off the last update closes its card in one step`() {
        setAnimatorScale(0f)
        composeRule.mainClock.autoAdvance = false
        show()
        composeRule.mainClock.advanceTimeBy(500)
        val before = reposTop()

        changeGroups(groups().copy(updates = listOf(updatable().withMove(BrowseExtensionMove.LEAVING))))
        composeRule.mainClock.advanceTimeByFrame()
        val after = reposTop()

        assertTrue("the rows below did not move up", after < before)
        composeRule.onNodeWithText(pending(1)).assertDoesNotExist()
        composeRule.mainClock.advanceTimeBy(500)
        assertEquals("the list still moves after two frames", after, reposTop(), 1f)
        changeGroups(groups().copy(updates = emptyList()))
        assertEquals("the list jumped when the move ended", after, reposTop(), 1f)
    }

    @Test
    fun `a new update opens the closing card again`() {
        composeRule.mainClock.autoAdvance = false
        show()
        composeRule.mainClock.advanceTimeBy(500)
        val header = shownHeight(pending(1))
        val leaving = updatable().withMove(BrowseExtensionMove.LEAVING)
        changeGroups(groups().copy(updates = listOf(leaving)))
        composeRule.mainClock.advanceTimeBy(80)
        assertTrue("the header does not close with the row", shownHeight(pending(1)) < header)

        changeGroups(groups().copy(updates = listOf(leaving, secondUpdate())))
        composeRule.mainClock.advanceTimeBy(400)

        assertEquals("header", header, shownHeight(pending(1)), 1f)
        assertEquals("new row", with(composeRule.density) { 64.dp.toPx() }, shownHeight(SECOND), 1f)
        composeRule.onNodeWithText(UPDATABLE).assertDoesNotExist()
        val top = reposTop()
        changeGroups(groups().copy(updates = listOf(secondUpdate())))
        assertEquals("the list jumped when the move ended", top, reposTop(), 1f)
    }

    @Test
    fun `a cancel in another row keeps the card open`() {
        composeRule.mainClock.autoAdvance = false
        val running = secondUpdate(InstallStep.Downloading)
        changedGroups = groups().copy(updates = listOf(updatable(), running))
        show()
        composeRule.mainClock.advanceTimeBy(500)
        val header = shownHeight(pending(2))
        val leaving = updatable().withMove(BrowseExtensionMove.LEAVING)
        changeGroups(groups().copy(updates = listOf(leaving, running)))
        composeRule.mainClock.advanceTimeBy(80)

        changeGroups(groups().copy(updates = listOf(leaving, secondUpdate())))
        composeRule.mainClock.advanceTimeBy(400)

        assertEquals("header", header, shownHeight(pending(1)), 1f)
        assertEquals("row", with(composeRule.density) { 64.dp.toPx() }, shownHeight(SECOND), 1f)
        composeRule.onNodeWithText(UPDATABLE).assertDoesNotExist()
    }

    @Test
    fun `a search removes a closing card at once`() {
        composeRule.mainClock.autoAdvance = false
        show()
        composeRule.mainClock.advanceTimeBy(500)
        changeGroups(groups().copy(updates = listOf(updatable().withMove(BrowseExtensionMove.LEAVING))))
        composeRule.mainClock.advanceTimeBy(80)

        changeGroups(groups().copy(updates = emptyList()))
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithText(pending(1)).assertDoesNotExist()
        composeRule.onNodeWithText(UPDATABLE).assertDoesNotExist()
        val top = reposTop()
        composeRule.mainClock.advanceTimeBy(500)
        assertEquals("the list still moves", top, reposTop(), 1f)
    }

    @Test
    fun `the pending count drops when a row starts to leave`() {
        composeRule.mainClock.autoAdvance = false
        changedGroups = groups().copy(updates = listOf(updatable(), secondUpdate()))
        show()
        composeRule.onAllNodesWithText(pending(2)).assertCountEquals(1)

        val leaving = updatable().withMove(BrowseExtensionMove.LEAVING)
        changeGroups(groups().copy(updates = listOf(leaving, secondUpdate())))

        composeRule.onAllNodesWithText(pending(1)).assertCountEquals(1)
    }

    private fun show(fontScale: Float = 1f) {
        this.fontScale = fontScale
        composeRule.setContent {
            view = LocalView.current
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalDensity provides Density(density, this@BrowseExtensionProgressTest.fontScale),
                LocalLayoutDirection provides direction,
            ) {
                TachiyomiPreviewTheme {
                    colors = MaterialTheme.colorScheme
                    BrowseExtensionsContent(
                        media = BrowseMedia.ALL,
                        groups = changedGroups ?: groups(),
                        query = "",
                        showPermissionBanner = false,
                        repoCount = 1,
                        contentPadding = PaddingValues(),
                        actions = BrowseExtensionActions(
                            onOpen = { opened += it.name },
                            onLongClick = { longPressed += it.name },
                            onUpdate = { acted += it.name },
                            onInstall = { acted += it.name },
                            onCancel = { cancelled += it.name },
                            onRetry = { retried += it.name },
                            onDismissError = { dismissed += it.name },
                        ),
                    )
                }
            }
        }
        if (composeRule.mainClock.autoAdvance) {
            composeRule.waitForIdle()
        } else {
            composeRule.mainClock.advanceTimeByFrame()
        }
    }

    private fun setStep(step: InstallStep) {
        composeRule.runOnIdle { installStep = step }
        composeRule.waitForIdle()
    }

    /** For tests that drive the clock: changes the step and composes one frame. */
    private fun changeStep(step: InstallStep) {
        composeRule.runOnIdle { installStep = step }
        // Lets the recomposer see the write. It does not advance the clock.
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun changeGroups(groups: BrowseExtensionGroups) {
        composeRule.runOnIdle { changedGroups = groups }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeByFrame()
    }

    /** Checks that the rows below the groups move in small steps, and that nothing moves when the move ends. */
    private fun assertSlides(moving: BrowseExtensionGroups, end: BrowseExtensionGroups) {
        composeRule.mainClock.autoAdvance = false
        show()
        composeRule.mainClock.advanceTimeBy(500)
        val tops = mutableListOf(reposTop())
        changeGroups(moving)
        tops += reposTop()
        repeat(24) {
            composeRule.mainClock.advanceTimeByFrame()
            tops += reposTop()
        }
        changeGroups(end)
        tops += reposTop()

        val steps = tops.zipWithNext { from, to -> abs(to - from) }
        val distance = abs(tops.last() - tops.first())
        val opens = tops.last() > tops.first()
        assertTrue(
            "the list moved back: $tops",
            tops.zipWithNext().all { (from, to) -> if (opens) to >= from - 1f else to <= from + 1f },
        )
        assertEquals("the slide is not done after 320 ms: $tops", tops.last(), tops[21], 1f)
        assertTrue("the rows below moved only $distance px", distance > with(composeRule.density) { 64.dp.toPx() })
        assertTrue("one step is ${steps.max()} of $distance px: $tops", steps.max() <= distance / 3)
        assertEquals("the list jumped when the move ended", 0f, steps.last(), 1f)
    }

    /** The top of the card below all groups. */
    private fun reposTop() =
        composeRule.onNodeWithText(MR.strings.label_extension_repos.text()).fetchSemanticsNode().boundsInRoot.top

    private fun pending(count: Int) =
        context.pluralStringResource(AYMR.plurals.browse_updates_pending, count, count)

    private fun inEachLayout(check: (String) -> Unit) {
        listOf(LayoutDirection.Ltr, LayoutDirection.Rtl).forEach { layoutDirection ->
            listOf(1f, 1.3f).forEach { scale ->
                composeRule.runOnIdle {
                    direction = layoutDirection
                    fontScale = scale
                }
                composeRule.waitForIdle()
                check("$layoutDirection at $scale")
            }
        }
    }

    /** Checks the space from [bounds] to the end of the card. In right-to-left the end is on the left. */
    private fun assertEndGap(message: String, expectedDp: Int, bounds: Rect) {
        val card = composeRule.onNodeWithText(UPDATABLE).pixelBounds()
        val gap = if (direction == LayoutDirection.Ltr) card.right - bounds.right else bounds.left - card.left
        assertEquals(message, with(composeRule.density) { expectedDp.dp.toPx() }, gap.toFloat(), 1f)
    }

    /** Checks the space between [text] and [control]. The text must be long enough to fill its column. */
    private fun assertTextGap(message: String, expectedDp: Int, text: String, control: SemanticsNodeInteraction) {
        val words = composeRule.onNodeWithText(text, substring = true, useUnmergedTree = true).pixelBounds()
        val bounds = control.pixelBounds()
        val gap = if (direction == LayoutDirection.Ltr) bounds.left - words.right else words.left - bounds.right
        assertEquals(message, with(composeRule.density) { expectedDp.dp.toPx() }, gap.toFloat(), 1f)
    }

    private fun icon(label: StringResource) =
        composeRule.onNodeWithContentDescription(label.text(), useUnmergedTree = true)

    private fun stepButton(step: InstallStep, index: Int): SemanticsNodeInteraction = when (step) {
        InstallStep.Idle -> button(if (index == 0) MR.strings.ext_update else MR.strings.ext_install)
        InstallStep.Installed -> described(MR.strings.ext_installed)[index]
        else -> described(MR.strings.action_cancel)[index]
    }

    /** The height of the filled shape in any color, from card color to card color through its center. */
    private fun Bitmap.pillHeight(button: SemanticsNodeInteraction): Float {
        val area = button.pixelBounds()
        val x = area.centerX()
        fun isCard(y: Int) = countOf(colors.surfaceContainer, Rect(x, y, x + 1, y + 1)) > 0
        val above = (area.centerY() downTo 0).first(::isCard)
        val below = (area.centerY() until height).first(::isCard)
        return (below - above - 1).toFloat()
    }

    private fun assertRowsStayInPlace() {
        val names = listOf(UPDATABLE, INSTALLABLE)
        val tops = names.map { nameTop(it) }

        InstallStep.entries.filter { it != InstallStep.Error }.forEach { step ->
            setStep(step)

            names.forEachIndexed { index, name ->
                composeRule.onNodeWithText(name).assertHeightIsEqualTo(64.dp)
                assertEquals("top of $name at $step", tops[index], nameTop(name), 1f)
            }
        }
    }

    private fun nameTop(name: String) =
        composeRule.onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top

    /** The height of the row that is on screen. A row that opens or closes is clipped. */
    private fun shownHeight(name: String) =
        composeRule.onNodeWithText(name).fetchSemanticsNode().boundsInRoot.height

    private fun setAnimatorScale(scale: Float) {
        ReflectionHelpers.callStaticMethod<Void>(
            ValueAnimator::class.java,
            "setDurationScale",
            ReflectionHelpers.ClassParameter.from(Float::class.javaPrimitiveType, scale),
        )
        assertEquals(scale, liveAnimatorDurationScale(), 0f)
    }

    private fun StringResource.text() = context.stringResource(this)

    private fun button(label: StringResource) = composeRule.onNodeWithText(label.text())

    private fun texts(label: StringResource): SemanticsNodeInteractionCollection =
        composeRule.onAllNodesWithText(label.text())

    private fun described(label: StringResource): SemanticsNodeInteractionCollection =
        composeRule.onAllNodesWithContentDescription(label.text())

    private fun textLayout(node: SemanticsNodeInteraction): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        val action = node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!
        check(action(results)) { "No text layout" }
        return results.single()
    }

    private fun bitmap(): Bitmap = composeRule.runOnIdle { view.toBitmap() }

    /** The width of the filled shape. The touch target around it is never narrower than 48 dp. */
    private fun visibleButtonWidth(): Float =
        bitmap().boundsOf(fillColor(), described(MR.strings.action_cancel)[0].pixelBounds()).width().toFloat()

    private fun fillColor(): Color = colors.primary.copy(alpha = 0.17f).compositeOver(colors.surface)

    private fun accentColor(): Color = colors.accentTextOn(background = fillColor(), primaryShare = 0.7f)

    private fun Rect.centeredSquare(sizeDp: Int): Rect {
        val half = with(composeRule.density) { sizeDp.dp.roundToPx() } / 2
        return Rect(centerX() - half, centerY() - half, centerX() + half, centerY() + half)
    }

    /** The smallest rectangle in [area] that holds all pixels of [color]. */
    private fun Bitmap.boundsOf(color: Color, area: Rect): Rect {
        val found = Rect()
        for (x in area.left until area.right) {
            for (y in area.top until area.bottom) {
                if (countOf(color, Rect(x, y, x + 1, y + 1)) > 0) found.union(Rect(x, y, x + 1, y + 1))
            }
        }
        assertTrue("no fill behind the ring", abs(found.width()) > 0)
        return found
    }

    private fun groups() = BrowseExtensionGroups(
        updates = listOf(updatable()),
        needsAction = emptyList(),
        installed = emptyList(),
        available = listOf("en" to listOf(installable())),
        isLoading = false,
        isRefreshing = false,
    )

    private fun longNamedGroups(): BrowseExtensionGroups {
        val update = updatable().item.extension as MangaExtension.Installed
        val install = installable().item.extension as AnimeExtension.Available
        val installed = fresh().item.extension as MangaExtension.Installed
        val shady = untrusted().item.extension as MangaExtension.Untrusted
        val source = AnimeExtension.Available.AnimeSource(1L, "en", "Source", "https://example.test")
        return groups().copy(
            updates = listOf(
                updatable().copy(item = MangaExtensionUiModel.Item(update.copy(name = LONG_UPDATE), installStep)),
            ),
            needsAction = listOf(
                untrusted().copy(
                    item = MangaExtensionUiModel.Item(shady.copy(versionName = LONG_VERSION), InstallStep.Idle),
                ),
            ),
            installed = listOf(
                fresh().copy(
                    item = MangaExtensionUiModel.Item(installed.copy(name = LONG_INSTALLED), InstallStep.Idle),
                ),
            ),
            available = listOf(
                "en" to listOf(
                    installable().copy(
                        item = AnimeExtensionUiModel.Item(
                            install.copy(name = LONG_INSTALL, sources = listOf(source)),
                            installStep,
                        ),
                    ),
                ),
            ),
        )
    }

    private fun movedGroups() = groups().copy(
        updates = listOf(updatable().withMove(BrowseExtensionMove.LEAVING)),
        installed = listOf(fresh().withMove(BrowseExtensionMove.ENTERING)),
    )

    private fun fresh() = BrowseExtensionRow.Manga(
        MangaExtensionUiModel.Item(
            MangaExtension.Installed(
                name = FRESH,
                pkgName = "m.fresh",
                versionName = "1.0",
                versionCode = 1,
                libVersion = 1.0,
                lang = "en",
                isNsfw = false,
                pkgFactory = null,
                sources = emptyList(),
                icon = null,
                isShared = false,
                signatureHash = "hash",
            ),
            InstallStep.Idle,
        ),
        BrowseExtensionKind.INSTALLED,
    )

    private fun untrusted() = BrowseExtensionRow.Manga(
        MangaExtensionUiModel.Item(
            MangaExtension.Untrusted("Shady", "m.shady", "1.0", 1, 1.0, "hash"),
            InstallStep.Idle,
        ),
        BrowseExtensionKind.ACTION,
    )

    private fun updatable() = BrowseExtensionRow.Manga(
        MangaExtensionUiModel.Item(
            MangaExtension.Installed(
                name = UPDATABLE,
                pkgName = "m.updatable",
                versionName = "1.0",
                versionCode = 1,
                libVersion = 1.0,
                lang = "en",
                isNsfw = false,
                pkgFactory = null,
                sources = emptyList(),
                icon = null,
                hasUpdate = true,
                isShared = false,
                signatureHash = "hash",
            ),
            installStep,
        ),
        BrowseExtensionKind.UPDATE,
    )

    private fun secondUpdate(step: InstallStep = InstallStep.Idle) = BrowseExtensionRow.Manga(
        MangaExtensionUiModel.Item(
            (updatable().item.extension as MangaExtension.Installed).copy(name = SECOND, pkgName = "m.second"),
            step,
        ),
        BrowseExtensionKind.UPDATE,
    )

    private fun installable() = BrowseExtensionRow.Anime(
        AnimeExtensionUiModel.Item(
            AnimeExtension.Available(
                name = INSTALLABLE,
                pkgName = "a.installable",
                versionName = "1.0",
                versionCode = 1,
                libVersion = 1.0,
                lang = "en",
                isNsfw = false,
                sources = emptyList(),
                apkName = "a.installable.apk",
                iconUrl = "",
                repoUrl = "https://example.test",
                signingKeyFingerprint = "hash",
            ),
            installStep,
        ),
        BrowseExtensionKind.AVAILABLE,
    )

    private companion object {
        const val LONG_UPDATE = "Update with a very long extension name"
        const val LONG_INSTALL = "Install with a very long extension name"
        const val LONG_INSTALLED = "Installed with a very long extension name"
        const val LONG_VERSION = "1.0 with a very long version text that needs more than one line"
        const val UPDATABLE = "Updatable"
        const val INSTALLABLE = "Installable"
        const val FRESH = "Fresh"
        const val SECOND = "Second"
        val RUNNING_STEPS = listOf(
            InstallStep.Pending to MR.strings.ext_pending,
            InstallStep.Downloading to MR.strings.ext_downloading,
            InstallStep.Installing to MR.strings.ext_installing,
        )
    }
}
