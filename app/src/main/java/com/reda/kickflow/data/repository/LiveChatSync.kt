package com.reda.kickflow.data.repository

import com.reda.kickflow.kick.models.ChatMessage

// The video on screen runs behind real time (HLS latency). Chat is shown only
// once the frame of the same moment is on screen, so it never spoils the video.
// A frame time that is wildly off from the clock is a bad time base (e.g. a
// local encoder clock): it is ignored and chat falls back to showing at once.
private const val LIVE_SYNC_MAX_BEHIND_MS = 120_000L
private const val LIVE_SYNC_MAX_AHEAD_MS = 30_000L

fun usableFrameEpochMs(frameEpochMs: Long, nowEpochMs: Long): Long? =
    frameEpochMs.takeIf {
        it > 0 && nowEpochMs - it in -LIVE_SYNC_MAX_AHEAD_MS..LIVE_SYNC_MAX_BEHIND_MS
    }

// Messages at or before the frame on screen (all of them when it is unknown),
// newest CHAT_MAX_MESSAGES. Messages without a timestamp are never held back.
fun visibleLiveMessages(
    buffer: List<ChatMessage>,
    frameEpochMs: Long?,
): List<ChatMessage> {
    val shown = if (frameEpochMs == null) {
        buffer
    } else {
        buffer.filter { (it.createdAtEpochMs ?: Long.MIN_VALUE) <= frameEpochMs }
    }
    return shown.takeLast(CHAT_MAX_MESSAGES)
}
