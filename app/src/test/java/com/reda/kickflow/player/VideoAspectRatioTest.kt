package com.reda.kickflow.player

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoAspectRatioTest {

    @Test
    fun landscapeIsUnchanged() {
        assertEquals(16f / 9f, videoAspectRatio(1920, 1080), 0.001f)
    }

    @Test
    fun portraitIsKeptTall() {
        assertEquals(9f / 16f, videoAspectRatio(1080, 1920), 0.001f)
    }

    @Test
    fun veryTallKeepsRealRatio() {
        assertEquals(0.4f, videoAspectRatio(400, 1000), 0.001f)
    }

    @Test
    fun veryWideKeepsRealRatio() {
        assertEquals(3f, videoAspectRatio(3000, 1000), 0.001f)
    }

    @Test
    fun unknownSizeFallsBackToSixteenNine() {
        assertEquals(16f / 9f, videoAspectRatio(0, 0), 0.001f)
        assertEquals(16f / 9f, videoAspectRatio(1280, 0), 0.001f)
    }
}
