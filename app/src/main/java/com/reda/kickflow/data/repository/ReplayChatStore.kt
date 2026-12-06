package com.reda.kickflow.data.repository

import com.reda.kickflow.kick.models.ChatMessage
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

// Windows fetched ahead of the playback position (60s).
const val REPLAY_PREFETCH_WINDOWS = 12

// Windows fetched behind the position after a seek (20s), so the chat is not
// empty right after jumping into the middle of a recording.
const val REPLAY_LOOKBEHIND_WINDOWS = 4

// Windows kept behind the playback position (10 min) before eviction.
private const val REPLAY_KEEP_BEHIND_WINDOWS = 120
private const val REPLAY_MAX_ATTEMPTS = 3

// The windows needed around the current one: the current window plus the
// prefetch ahead, in fetch order (current first, so messages appear ASAP).
fun replayNeededWindows(currentWindowMs: Long): List<Long> =
    (0..REPLAY_PREFETCH_WINDOWS).map { currentWindowMs + it * CHAT_REPLAY_WINDOW_MS }

// Fetch order after the position moved: the current window first (messages
// appear ASAP), then a short look-behind, then the prefetch ahead. Windows
// already stored are skipped by the caller, so during normal playback only the
// far end of the prefetch is actually requested.
fun replayFetchOrder(currentWindowMs: Long): List<Long> {
    val behind = (1..REPLAY_LOOKBEHIND_WINDOWS)
        .map { currentWindowMs - it * CHAT_REPLAY_WINDOW_MS }
        .filter { it >= 0 }
    return listOf(currentWindowMs) + behind + replayNeededWindows(currentWindowMs).drop(1)
}

// True when the playback position left the usual forward creep (a seek or a
// skip): work queued for the old position is then stale.
fun isReplayJump(previousWindowMs: Long, currentWindowMs: Long): Boolean =
    previousWindowMs >= 0 &&
        (currentWindowMs < previousWindowMs ||
            currentWindowMs - previousWindowMs > 2 * CHAT_REPLAY_WINDOW_MS)

// Messages visible at a playback position: every stored message whose
// timestamp is at or before the position, de-duplicated by id, oldest first.
// Seeking backward re-shows earlier messages; seeking forward hides later ones.
// Only the newest CHAT_MAX_MESSAGES are returned, so ten minutes of stored
// windows never turn into a ten-minute list.
fun visibleReplayMessages(
    windows: Map<Long, List<ChatMessage>>,
    anchorEpochMs: Long,
    positionMs: Long,
): List<ChatMessage> {
    val byId = mutableMapOf<String, ChatMessage>()
    for (messages in windows.values) {
        for (message in messages) byId[message.id] = message
    }
    return byId.values
        .filter { (it.createdAtEpochMs ?: Long.MAX_VALUE) <= anchorEpochMs + positionMs }
        .sortedWith(
            compareBy<ChatMessage> { it.createdAtEpochMs ?: Long.MAX_VALUE }.thenBy { it.id },
        )
        .takeLast(CHAT_MAX_MESSAGES)
}

// Windowed store for VOD/clip replay chat. A window is only marked resolved
// after its fetch succeeds, so a failed window is retried instead of staying
// empty forever; evicted windows can be fetched again when the user seeks
// back to them. Fetches run one window at a time (sequential) so a burst of
// concurrent requests cannot wedge the panel.
class ReplayChatStore(
    private val fetchWindow: suspend (windowStartMs: Long) -> Result<List<ChatMessage>>,
) {
    private val windows = mutableMapOf<Long, List<ChatMessage>>()
    private val attempts = mutableMapOf<Long, Int>()

    fun isResolved(windowMs: Long): Boolean = windows.containsKey(windowMs)
    fun attemptsOf(windowMs: Long): Int = attempts[windowMs] ?: 0
    fun canRetry(windowMs: Long): Boolean = attemptsOf(windowMs) < REPLAY_MAX_ATTEMPTS

    // A fresh attempt budget whenever playback (re)enters a window.
    fun resetAttempts(windowMs: Long) {
        attempts.remove(windowMs)
    }

    // Fetches one window. A throwing fetch counts as a failure, never an
    // exception escaping to the caller: the panel survives a bad window.
    suspend fun fetchOne(windowMs: Long): Boolean {
        if (windows.containsKey(windowMs)) return true
        val result = try {
            fetchWindow(windowMs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
        // A fetch cancelled by a seek can come back as a plain failure (the
        // HTTP layer folds cancellation into a Result): it is not a failed window.
        currentCoroutineContext().ensureActive()
        return result.fold(
            onSuccess = { messages ->
                windows[windowMs] = messages
                attempts.remove(windowMs)
                true
            },
            onFailure = {
                attempts[windowMs] = attemptsOf(windowMs) + 1
                false
            },
        )
    }

    fun visibleMessages(anchorEpochMs: Long, positionMs: Long): List<ChatMessage> =
        visibleReplayMessages(windows, anchorEpochMs, positionMs)

    fun evictBefore(windowMs: Long) {
        windows.keys.removeIf { it < windowMs }
        attempts.keys.removeIf { it < windowMs }
    }

    fun keepBehind(currentWindowMs: Long) {
        evictBefore(currentWindowMs - REPLAY_KEEP_BEHIND_WINDOWS * CHAT_REPLAY_WINDOW_MS)
    }
}
