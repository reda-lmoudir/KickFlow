package com.reda.kickflow.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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

// Runs the REAL app with the network faked, and drives the exact flow Reda
// reported: open a channel page, tap a Past broadcast or a clip. The tap
// must open the same Flow-style player screen as a live stream — on the
// a1ea6af build it crashed the app instead ("Something went wrong").
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [34])
class VodClipPlayerNavigationTest {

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

    private fun openChannel() {
        assertTrue("Home never loaded", waitForNode("wesley agora fala!!!!"))
        composeRule.onNodeWithText("gbacesso · Just Chatting")
            .performScrollTo().performClick()
        assertTrue("Channel never loaded", waitForNode("WUBATHON DAY 3 - CHILLIN"))
        assertTrue("Clip never loaded", waitForNode("end N1 ceremony"))
    }

    // The player screen always renders the chat header — "Chat" while
    // loading or on error, "Chat replay" once a recording is Ready — so
    // reaching either proves the tap opened the player instead of crashing.
    private fun assertPlayerOpened() {
        composeRule.waitForIdle()
        assertFalse("App crashed after the tap", composeRule.activity.isFinishing)
        val opened = waitForNode("Chat") || waitForNode("Chat replay")
        if (!opened) {
            // Diagnostic: say where the app actually is.
            val stillOnChannel =
                composeRule.onAllNodesWithText("Past broadcasts").fetchSemanticsNodes().isNotEmpty()
            val playerError =
                composeRule.onAllNodesWithText("Couldn't play this stream").fetchSemanticsNodes().isNotEmpty()
            throw AssertionError(
                "Player screen never opened (stillOnChannel=$stillOnChannel, playerError=$playerError)",
            )
        }
    }

    @Test
    fun tappingVodOpensPlayerWithoutCrashing() {
        openChannel()
        composeRule.onNodeWithText("WUBATHON DAY 3 - CHILLIN")
            .performScrollTo().performClick()
        assertPlayerOpened()
    }

    @Test
    fun tappingClipOpensPlayerWithoutCrashing() {
        openChannel()
        // The Clips section sits below the fold: swipe the page up until the
        // clip card is on screen, then tap it. (performScrollTo alone does
        // not bring a LazyRow item into view vertically.)
        repeat(3) {
            composeRule.onRoot().performTouchInput { swipeUp() }
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText("end N1 ceremony")
            .performScrollTo().performClick()
        assertPlayerOpened()
    }
}
