package com.reda.kickflow.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatViewerCountTest {

    @Test
    fun formatsSmallCounts() {
        assertEquals("0", formatViewerCount(0))
        assertEquals("999", formatViewerCount(999))
    }

    @Test
    fun formatsThousands() {
        assertEquals("1K", formatViewerCount(1_000))
        assertEquals("10K", formatViewerCount(10_029))
        assertEquals("15.2K", formatViewerCount(15_200))
        assertEquals("273.7K", formatViewerCount(273_736))
    }

    @Test
    fun formatsMillions() {
        assertEquals("1.3M", formatViewerCount(1_250_000))
        assertEquals("2M", formatViewerCount(2_000_000))
    }
}
