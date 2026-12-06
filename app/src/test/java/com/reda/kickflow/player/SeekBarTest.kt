package com.reda.kickflow.player

import com.reda.kickflow.ui.screens.seekFraction
import org.junit.Assert.assertEquals
import org.junit.Test

class SeekBarTest {

    @Test
    fun startOfLongVodIsAtFarLeft() {
        // Reda's screenshot: 0:03 of 7:45:09 — the thumb must sit at the
        // far left, never at the far right.
        assertEquals(0.0001f, seekFraction(3_000, 27_909_000), 0.0001f)
    }

    @Test
    fun halfWayIsHalf() {
        assertEquals(0.5f, seekFraction(5_000, 10_000), 0.0001f)
    }

    @Test
    fun endIsOne() {
        assertEquals(1f, seekFraction(10_000, 10_000), 0f)
    }

    @Test
    fun zeroDurationIsZero() {
        assertEquals(0f, seekFraction(1_000, 0), 0f)
    }

    @Test
    fun pastEndClampsToOne() {
        assertEquals(1f, seekFraction(20_000, 10_000), 0f)
    }

    @Test
    fun negativeClampsToZero() {
        assertEquals(0f, seekFraction(-500, 10_000), 0f)
    }

    @Test
    fun bufferedFractionUsesSameMath() {
        assertEquals(0.25f, seekFraction(2_500, 10_000), 0.0001f)
    }
}
