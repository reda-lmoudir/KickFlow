package com.reda.kickflow.data.repository

import com.reda.kickflow.kick.models.ChatMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

class ChatSyncTest {

    private fun message(id: String, at: Long?) = ChatMessage(
        id = id,
        username = "alice",
        colorHex = null,
        content = "hi",
        createdAtEpochMs = at,
    )

    // ---- live: chat follows the frame on screen ----

    @Test
    fun frameTimeNearNowIsUsable() {
        assertEquals(990_000L, usableFrameEpochMs(990_000L, 1_000_000L))
        // Slightly ahead of the device clock (clock skew) is still fine.
        assertEquals(1_010_000L, usableFrameEpochMs(1_010_000L, 1_000_000L))
    }

    @Test
    fun unknownOrImplausibleFrameTimeIsIgnored() {
        assertNull(usableFrameEpochMs(0L, 1_000_000L))
        assertNull(usableFrameEpochMs(1_000_000L - 200_000L, 1_000_000L))
        assertNull(usableFrameEpochMs(1_000_000L + 60_000L, 1_000_000L))
    }

    @Test
    fun liveChatHoldsBackMessagesNewerThanTheFrame() {
        val buffer = listOf(message("a", 1_000), message("b", 2_000), message("c", 3_000))
        assertEquals(listOf("a", "b"), visibleLiveMessages(buffer, 2_000).map { it.id })
        assertEquals(listOf("a", "b", "c"), visibleLiveMessages(buffer, 9_000).map { it.id })
        assertTrue(visibleLiveMessages(buffer, 500).isEmpty())
    }

    @Test
    fun withoutFrameTimeEverythingShowsLikeBefore() {
        val buffer = listOf(message("a", 1_000), message("b", 2_000))
        assertEquals(listOf("a", "b"), visibleLiveMessages(buffer, null).map { it.id })
    }

    @Test
    fun messagesWithoutTimestampAreNeverHeldBack() {
        val buffer = listOf(message("a", 1_000), message("n", null))
        assertEquals(listOf("a", "n"), visibleLiveMessages(buffer, 500 + 1_000).map { it.id })
    }

    @Test
    fun liveChatShowsOnlyTheNewestMessages() {
        val buffer = (1..250).map { message("m$it", it * 100L) }
        val visible = visibleLiveMessages(buffer, 1_000_000L)
        assertEquals(CHAT_MAX_MESSAGES, visible.size)
        assertEquals("m250", visible.last().id)
        assertEquals("m51", visible.first().id)
    }

    @Test
    fun mergeRespectsTheGivenLimit() {
        val merged = mergeChatMessages(
            emptyList(),
            (1..5).map { message("m$it", it * 100L) },
            limit = 3,
        )
        assertEquals(listOf("m3", "m4", "m5"), merged.map { it.id })
    }

    // ---- replay: seeks and look-behind ----

    @Test
    fun fetchOrderIsCurrentThenLookBehindThenAhead() {
        val order = replayFetchOrder(100_000L)
        assertEquals(100_000L, order.first())
        assertEquals(
            listOf(95_000L, 90_000L, 85_000L, 80_000L),
            order.subList(1, 1 + REPLAY_LOOKBEHIND_WINDOWS),
        )
        assertEquals(105_000L, order[1 + REPLAY_LOOKBEHIND_WINDOWS])
        assertEquals(1 + REPLAY_LOOKBEHIND_WINDOWS + REPLAY_PREFETCH_WINDOWS, order.size)
    }

    @Test
    fun lookBehindNeverGoesBeforeTheStartOfTheRecording() {
        val order = replayFetchOrder(5_000L)
        assertTrue(order.all { it >= 0 })
        assertEquals(listOf(5_000L, 0L, 10_000L), order.take(3))
        assertEquals(listOf(0L), replayFetchOrder(0L).take(1))
    }

    @Test
    fun forwardCreepIsNotAJumpButSeeksAre() {
        assertFalse(isReplayJump(-1L, 0L))
        assertFalse(isReplayJump(0L, 5_000L))
        assertFalse(isReplayJump(0L, 10_000L))
        assertTrue(isReplayJump(0L, 15_000L))
        assertTrue(isReplayJump(60_000L, 55_000L))
    }

    @Test
    fun replayShowsOnlyTheNewestMessagesNotTenMinutes() {
        val anchor = 1_000_000L
        val windows = mapOf(
            0L to (1..300).map { message("m$it", anchor + it * 10L) },
        )
        val visible = visibleReplayMessages(windows, anchor, 60_000)
        assertEquals(CHAT_MAX_MESSAGES, visible.size)
        assertEquals("m300", visible.last().id)
    }

    // ---- a seek cancels a fetch: that is not a failed window ----

    @Test
    fun cancelledFetchDoesNotCountAsAFailedAttempt() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val store = ReplayChatStore {
            gate.await()
            Result.success(emptyList())
        }
        val job = launch { store.fetchOne(0L) }
        yield()
        job.cancel()
        job.join()
        assertEquals(0, store.attemptsOf(0L))
        assertFalse(store.isResolved(0L))
    }

    @Test
    fun cancellationFoldedIntoAResultIsStillNotAFailedAttempt() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        // The HTTP layer turns a cancelled request into Result.failure.
        val store = ReplayChatStore {
            try {
                gate.await()
                Result.success(emptyList())
            } catch (e: CancellationException) {
                Result.failure(e)
            }
        }
        val job = launch { store.fetchOne(0L) }
        yield()
        job.cancel()
        job.join()
        assertEquals(0, store.attemptsOf(0L))
    }
}
