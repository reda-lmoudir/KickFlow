package com.reda.kickflow.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.rules.ActivityScenarioRule
import kotlinx.serialization.Serializable
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Reproduces the reported bug: open Categories from Home, press system Back.
// The app must return to Home, not finish/exit.
@Serializable
private sealed interface ReproDestination {
    @Serializable
    data object Home : ReproDestination

    @Serializable
    data object Categories : ReproDestination
}

class SharedViewModel : ViewModel()

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NavigationBackTest {

    @get:Rule
    val composeRule: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity> =
        createAndroidComposeRule()

    private fun setNavContent(withSharedViewModelLookup: Boolean) {
        composeRule.setContent {
            val controller = rememberNavController()
            NavHost(navController = controller, startDestination = ReproDestination.Home) {
                composable<ReproDestination.Home> {
                    Button(onClick = { controller.navigate(ReproDestination.Categories) }) {
                        Text("See all")
                    }
                }
                composable<ReproDestination.Categories> {
                    if (withSharedViewModelLookup) {
                        val homeEntry = remember(controller) {
                            controller.getBackStackEntry(ReproDestination.Home)
                        }
                        ViewModelProvider(homeEntry)[SharedViewModel::class.java]
                    }
                    Text("Categories")
                }
            }
        }
    }

    private fun pressBack() {
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
    }

    // Control: plain Home -> Categories push, no shared-ViewModel lookup.
    @Test
    fun backFromCategories_returnsToHome_withoutSharedViewModel() {
        setNavContent(withSharedViewModelLookup = false)
        composeRule.onNodeWithText("See all").performClick()
        composeRule.onNodeWithText("Categories").assertIsDisplayed()
        pressBack()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("See all").assertIsDisplayed()
        assertFalse(composeRule.activity.isFinishing)
    }

    // Exact app pattern: Categories looks up Home's back-stack entry and
    // takes a ViewModel scoped to it (what hiltViewModel(homeEntry) does).
    @Test
    fun backFromCategories_returnsToHome_withSharedViewModelLookup() {
        setNavContent(withSharedViewModelLookup = true)
        composeRule.onNodeWithText("See all").performClick()
        composeRule.onNodeWithText("Categories").assertIsDisplayed()
        pressBack()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("See all").assertIsDisplayed()
        assertFalse(composeRule.activity.isFinishing)
    }

    // On Home (the start destination) there is nothing to pop, so Back
    // finishes the Activity — normal exit behavior from Home.
    @Test
    fun backFromHome_finishesActivity() {
        setNavContent(withSharedViewModelLookup = true)
        composeRule.onNodeWithText("See all").assertIsDisplayed()
        pressBack()
        composeRule.waitForIdle()
        org.junit.Assert.assertTrue(composeRule.activity.isFinishing)
    }
}
