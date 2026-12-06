package com.reda.kickflow.data.repository

import com.reda.kickflow.kick.models.ChatMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplayChatStoreTest {

    private fun message(id: String, createdAtEpochMs: Long) =
        ChatMessage(
            id = id,
            username = "alice",
            colorHex = null,
            content = "hi",
            createdAtEpochMs = createdAtEpochMs,
        )

    private val anchor = 1_000_000L

    private fun twoWindowStore() = ReplayChatStore { window ->
        Result.success(
            when (window) {
                0L -> listOf(message("a", anchor + 1_000), message("b", anchor + 3_000))
                5_000L -> listOf(message("c", anchor + 6_000))
                else -> emptyList()
            },
        )
    }

    @Test
    fun visibleMessagesFollowPlaybackPosition() = runBlocking {
        val store = twoWindowStore()
        assertTrue(store.fetchOne(0L))
        assertTrue(store.fetchOne(5_000L))
        assertEquals(listOf("a"), store.visibleMessages(anchor, 2_000).map { it.id })
        assertEquals(listOf("a", "b", "c"), store.visibleMessages(anchor, 7_000).map { it.id })
    }

    @Test
    fun seekingBackwardReshowsEarlierMessages() = runBlocking {
        val store = twoWindowStore()
        store.fetchOne(0L)
        store.fetchOne(5_000L)
        assertEquals(listOf("a", "b", "c"), store.visibleMessages(anchor, 7_000).map { it.id })
        assertEquals(listOf("a"), store.visibleMessages(anchor, 2_000).map { it.id })
    }

    @Test
    fun failedWindowIsRetriedNotStuck() = runBlocking {
        var calls = 0
        val store = ReplayChatStore {
            calls++
            if (calls < 3) Result.failure(IllegalStateException("boom"))
            else Result.success(listOf(message("a", anchor + 1_000)))
        }
        assertFalse(store.fetchOne(0L))
        assertFalse(store.fetchOne(0L))
        assertTrue(store.canRetry(0L))
        assertTrue(store.fetchOne(0L))
        assertTrue(store.isResolved(0L))
        assertEquals(listOf("a"), store.visibleMessages(anchor, 2_000).map { it.id })
    }

    @Test
    fun throwingFetchNeverEscapes() = runBlocking {
        val store = ReplayChatStore { _: Long -> throw RuntimeException("network down") }
        assertFalse(store.fetchOne(0L))
        assertFalse(store.isResolved(0L))
        assertEquals(1, store.attemptsOf(0L))
        assertTrue(store.visibleMessages(anchor, 5_000).isEmpty())
    }

    @Test
    fun attemptsRunOutThenResetOnReentry() = runBlocking {
        val store = ReplayChatStore { _: Long ->
            Result.failure(IllegalStateException("boom"))
        }
        repeat(3) { assertFalse(store.fetchOne(0L)) }
        assertFalse(store.canRetry(0L))
        store.resetAttempts(0L)
        assertTrue(store.canRetry(0L))
    }

    @Test
    fun evictedWindowsCanBeFetchedAgain() = runBlocking {
        val store = ReplayChatStore { _: Long ->
            Result.success(listOf(message("a", anchor + 1_000)))
        }
        assertTrue(store.fetchOne(0L))
        store.evictBefore(60_000L)
        assertFalse(store.isResolved(0L))
        assertTrue(store.fetchOne(0L))
    }

    @Test
    fun neededWindowsStartAtCurrentAndPrefetchAhead() {
        val needed = replayNeededWindows(10_000L)
        assertEquals(10_000L, needed.first())
        assertEquals(REPLAY_PREFETCH_WINDOWS + 1, needed.size)
        assertEquals(
            10_000L + REPLAY_PREFETCH_WINDOWS * CHAT_REPLAY_WINDOW_MS,
            needed.last(),
        )
    }

    @Test
    fun duplicateIdsAcrossWindowsAreDeduped() {
        val windows = mapOf(
            0L to listOf(message("a", anchor + 1_000)),
            5_000L to listOf(message("a", anchor + 1_000), message("b", anchor + 6_000)),
        )
        assertEquals(
            listOf("a", "b"),
            visibleReplayMessages(windows, anchor, 7_000).map { it.id },
        )
    }
}
