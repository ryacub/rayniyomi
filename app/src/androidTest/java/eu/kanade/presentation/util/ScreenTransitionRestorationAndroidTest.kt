package eu.kanade.presentation.util

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import cafe.adriel.voyager.core.annotation.ExperimentalVoyagerApi
import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.LocalNavigatorSaver
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.NavigatorDisposeBehavior
import cafe.adriel.voyager.navigator.NavigatorSaver
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalVoyagerApi::class, InternalVoyagerApi::class)
@RunWith(AndroidJUnit4::class)
class ScreenTransitionRestorationAndroidTest {

    @get:Rule
    val compose = createComposeRule()

    private class RestoredScreen(override val key: ScreenKey) : Screen {
        @Composable
        override fun Content() {
            var counter by rememberSaveable { mutableIntStateOf(0) }
            Text(
                text = counter.toString(),
                modifier = Modifier.testTag("counter").clickable { counter++ },
            )
        }
    }

    private val recreatingSaver = NavigatorSaver<Any> { _, key, stateHolder, disposeBehavior, parent ->
        listSaver(
            save = { navigator -> navigator.items.map { it.key } },
            restore = { keys ->
                Navigator(keys.map(::RestoredScreen), key, stateHolder, disposeBehavior, parent)
            },
        )
    }

    @Test
    fun screenStateSurvivesRestoreWhenTheRootIsRecreatedWithTheSameKey() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            CompositionLocalProvider(LocalNavigatorSaver provides recreatingSaver) {
                Navigator(
                    screen = RestoredScreen("root"),
                    disposeBehavior = NavigatorDisposeBehavior(
                        disposeNestedNavigators = false,
                        disposeSteps = true,
                    ),
                    key = "root-navigator",
                ) { navigator ->
                    ScreenTransition(
                        navigator = navigator,
                        transition = { fadeIn() togetherWith fadeOut() },
                    )
                }
            }
        }
        compose.onNodeWithTag("counter").performClick()
        compose.onNodeWithTag("counter").assertTextEquals("1")

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithTag("counter").assertTextEquals("1")
    }

    @Test
    fun pushingAScreenOfTheSameClassAnimatesBetweenTwoSlots() {
        lateinit var navigator: Navigator
        compose.setContent {
            Navigator(screen = RestoredScreen("first")) { nav ->
                navigator = nav
                ScreenTransition(
                    navigator = nav,
                    transition = { fadeIn(tween(TRANSITION_MILLIS)) togetherWith fadeOut(tween(TRANSITION_MILLIS)) },
                )
            }
        }
        compose.mainClock.autoAdvance = false

        compose.runOnIdle { navigator.push(RestoredScreen("second")) }
        compose.mainClock.advanceTimeBy(TRANSITION_MILLIS / 2L)

        compose.onAllNodesWithTag("counter").assertCountEquals(2)
    }

    private companion object {
        const val TRANSITION_MILLIS = 1_000
    }
}
