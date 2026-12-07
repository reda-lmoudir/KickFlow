package com.reda.kickflow.player

import com.reda.kickflow.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QualityLabelTest {

    @Test
    fun fullHdSixtyFps() {
        assertEquals("1080p60", qualityLabel(1080, 60f))
    }

    @Test
    fun fractionalSixtyFpsRoundsUp() {
        assertEquals("1080p60", qualityLabel(1080, 59.94f))
    }

    @Test
    fun hdSixtyFps() {
        assertEquals("720p60", qualityLabel(720, 60f))
    }

    @Test
    fun thirtyFpsHasNoSuffix() {
        assertEquals("480p", qualityLabel(480, 30f))
    }

    @Test
    fun fiftyFpsKeepsSuffix() {
        assertEquals("720p50", qualityLabel(720, 50f))
    }

    @Test
    fun unknownHeightFallsBackToAuto() {
        assertEquals("Auto", qualityLabel(0, 30f))
    }

    @Test
    fun fullHdDescription() {
        assertEquals(R.string.player_quality_full_hd, qualityDescriptionRes(1080))
        assertEquals(R.string.player_quality_full_hd, qualityDescriptionRes(1440))
    }

    @Test
    fun hdDescription() {
        assertEquals(R.string.player_quality_hd, qualityDescriptionRes(720))
    }

    @Test
    fun sdDescription() {
        assertEquals(R.string.player_quality_sd, qualityDescriptionRes(480))
    }

    @Test
    fun lowHeightHasNoDescription() {
        assertNull(qualityDescriptionRes(360))
        assertNull(qualityDescriptionRes(160))
        assertNull(qualityDescriptionRes(0))
    }
}
