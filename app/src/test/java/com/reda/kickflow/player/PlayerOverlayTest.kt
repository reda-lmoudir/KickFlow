package com.reda.kickflow.player

import com.reda.kickflow.ui.screens.overlayConfigFor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerOverlayTest {

    @Test
    fun liveHasNoSeekControlsAndShowsLiveBadge() {
        val config = overlayConfigFor(isLive = true)
        assertFalse(config.showSeekControls)
        assertTrue(config.showLiveBadge)
    }

    @Test
    fun recordingsHaveSeekControlsAndNoLiveBadge() {
        val config = overlayConfigFor(isLive = false)
        assertTrue(config.showSeekControls)
        assertFalse(config.showLiveBadge)
    }
}
