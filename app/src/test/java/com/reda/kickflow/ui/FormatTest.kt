package com.reda.kickflow.ui

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {

    @Test
    fun formatDurationMsWithHours() {
        assertEquals("47:59:57", formatDurationMs(172797000L))
        assertEquals("5:02:44", formatDurationMs(18164000L))
    }

    @Test
    fun formatDurationMsUnderOneHour() {
        assertEquals("0:45", formatDurationMs(45_000L))
        assertEquals("12:05", formatDurationMs(725_000L))
    }

    @Test
    fun formatDurationSec() {
        assertEquals("2:22", formatDurationSec(142L))
        assertEquals("3:00", formatDurationSec(180L))
        assertEquals("0:00", formatDurationSec(0L))
    }

    @Test
    fun formatDateRendersInUtc() {
        assertEquals(
            "Dec 1, 2026",
            formatDate(Instant.parse("2026-12-01T22:24:42Z").toEpochMilli()),
        )
        assertEquals("", formatDate(null))
    }

    @Test
    fun formatFileSizeUsesDecimalUnits() {
        assertEquals("0 B", formatFileSize(0))
        assertEquals("999 B", formatFileSize(999))
        assertEquals("12 KB", formatFileSize(12_000))
        assertEquals("340 MB", formatFileSize(340_000_000))
        assertEquals("1.2 GB", formatFileSize(1_200_000_000))
        assertEquals("0 B", formatFileSize(-5))
    }
}
