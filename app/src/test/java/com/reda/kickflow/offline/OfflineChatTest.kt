package com.reda.kickflow.offline

import com.reda.kickflow.data.local.toChatMessage
import com.reda.kickflow.data.local.toOfflineEntity
import com.reda.kickflow.kick.models.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineChatTest {

    @Test
    fun windows_emptyForZeroOrNegativeDuration() {
        assertTrue(chatDownloadWindows(0).isEmpty())
        assertTrue(chatDownloadWindows(-5_000).isEmpty())
    }

    @Test
    fun windows_singleWindowForShortVod() {
        assertEquals(listOf(0L), chatDownloadWindows(1))
        assertEquals(listOf(0L), chatDownloadWindows(5_000))
    }

    @Test
    fun windows_partialLastWindow() {
        assertEquals(listOf(0L, 5_000L), chatDownloadWindows(5_001))
        assertEquals(listOf(0L, 5_000L, 10_000L), chatDownloadWindows(12_000))
    }

    @Test
    fun windows_threeHourVod() {
        val windows = chatDownloadWindows(3 * 60 * 60 * 1_000L)
        assertEquals(2_160, windows.size)
        assertEquals(0L, windows.first())
        assertEquals(10_795_000L, windows.last())
        // 5s steps, no gaps.
        assertTrue(windows.zipWithNext().all { (a, b) -> b - a == 5_000L })
    }

    @Test
    fun entity_roundTripPreservesMessage() {
        val message = ChatMessage(
            id = "m1",
            username = "reda",
            colorHex = "#FF0000",
            content = "hello chat",
            createdAtEpochMs = 1_700_000_000_000L,
            badges = listOf("moderator", "subscriber"),
            replyToUsername = "alice",
            replyToContent = "hi",
        )
        val entity = message.toOfflineEntity(videoId = 42L)
        assertEquals(message, entity?.toChatMessage())
    }

    @Test
    fun entity_dropsMessageWithoutTimestamp() {
        val message = ChatMessage(
            id = "m2",
            username = "reda",
            colorHex = null,
            content = "no time",
            createdAtEpochMs = null,
        )
        assertNull(message.toOfflineEntity(videoId = 42L))
    }

    @Test
    fun entity_emptyBadgesRoundTrip() {
        val message = ChatMessage(
            id = "m3",
            username = "bob",
            colorHex = null,
            content = "plain",
            createdAtEpochMs = 100L,
            badges = emptyList(),
        )
        val restored = message.toOfflineEntity(videoId = 7L)?.toChatMessage()
        assertEquals(emptyList<String>(), restored?.badges)
    }
}
