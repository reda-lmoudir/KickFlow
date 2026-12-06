package com.reda.kickflow.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerServiceStartTest {
    @Test
    fun startsOnlyWhenPlayingAndNotStarted() {
        assertTrue(shouldStartPlaybackService(isPlaying = true, serviceStarted = false))
        assertFalse(shouldStartPlaybackService(isPlaying = true, serviceStarted = true))
        assertFalse(shouldStartPlaybackService(isPlaying = false, serviceStarted = false))
        assertFalse(shouldStartPlaybackService(isPlaying = false, serviceStarted = true))
    }
}
