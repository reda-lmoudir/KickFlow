package com.reda.kickflow.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.reda.kickflow.MainActivity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Runs the REAL app (MainActivity + KickFlowApp + real Hilt ViewModels + real screens)
// with the network faked, and drives the exact flow Reda reported:
// Home -> "See all" -> Categories screen -> system Back -> must land back on Home.
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [34])
class KickFlowAppBackTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun waitForNode(text: String, timeoutMs: Long = 20_000): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        val mainLooper = android.os.Looper.getMainLooper()
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(mainLooper).idle()
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()) return true
            Thread.sleep(100)
        }
        return false
    }

    private fun goToCategories() {
        assertTrue("Home never loaded", waitForNode("wesley agora fala!!!!"))
        // "See all" is the last card of a horizontal LazyRow, so it is only composed
        // once scrolled into view: swipe the row left until it appears, then tap it.
        var found = false
        repeat(5) {
            if (waitForNode("See all", 2_000)) {
                found = true
                return@repeat
            }
            composeRule.onNodeWithText("All").performTouchInput { swipeLeft() }
            composeRule.waitForIdle()
        }
        assertTrue("See all card never scrolled into view", found)
        composeRule.onNodeWithText("See all").performScrollTo().performClick()
        assertTrue("Categories never loaded", waitForNode("Just Chatting"))
    }

    @Test
    fun backFromCategoriesReturnsToHome() {
        diagnoseHomeState()
        goToCategories()
        composeRule.onNodeWithText("Categories").assertIsDisplayed()

        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()

        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("wesley agora fala!!!!").assertIsDisplayed()
    }

    // Diagnostic: report which Home state the real app reaches (Content vs Error).
    private fun diagnoseHomeState() {
        val vm = androidx.lifecycle.ViewModelProvider(composeRule.activity)
            .get(com.reda.kickflow.ui.screens.HomeViewModel::class.java)
        val deadline = System.currentTimeMillis() + 20_000
        val mainLooper = android.os.Looper.getMainLooper()
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(mainLooper).idle()
            composeRule.waitForIdle()
            val state = vm.uiState.value
            if (state !is com.reda.kickflow.ui.screens.HomeUiState.Loading) {
                if (state is com.reda.kickflow.ui.screens.HomeUiState.Error) {
                    throw AssertionError("Home is in Error state: ${state.message}")
                }
                return
            }
            Thread.sleep(100)
        }
        throw AssertionError("HomeViewModel stuck in Loading for 20s: ${vm.uiState.value}")
    }

    // First Back on the unfiltered root Home shows an exit confirmation
    // instead of closing the app straight away.
    @Test
    fun backFromHomeShowsExitDialog() {
        assertTrue("Home never loaded", waitForNode("wesley agora fala!!!!"))
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()

        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Are you sure you want to exit?").assertIsDisplayed()

        // Cancel dismisses the dialog and stays in the app.
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("wesley agora fala!!!!").assertIsDisplayed()

        // Back again, then Exit closes the app.
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Exit").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.activity.isFinishing)
    }

    // Regression test for Reda's report: after picking a category (from the
    // Categories screen or the Home row) the feed is filtered and Home is the
    // start destination, so plain Back used to exit the app. Now Back clears
    // the filter and returns to the unfiltered Home feed instead.
    @Test
    fun backFromFilteredHomeReturnsToUnfilteredHome() {
        diagnoseHomeState()
        goToCategories()
        composeRule.onNodeWithText("Just Chatting").performScrollTo().performClick()
        assertTrue("Filtered feed never loaded", waitForNode("Just Chatting stream"))

        composeRule.activity.onBackPressedDispatcher.onBackPressed()

        assertFalse(composeRule.activity.isFinishing)
        assertTrue("Unfiltered feed never came back", waitForNode("wesley agora fala!!!!"))
    }
}
