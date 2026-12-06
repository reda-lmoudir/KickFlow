package com.reda.kickflow.data.repository

import com.reda.kickflow.kick.KickChat
import com.reda.kickflow.kick.SevenTv
import com.reda.kickflow.kick.models.ChatMessage
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

// Replay windows are 5 seconds: the messages endpoint returns the messages in
// the ~5s window starting at the requested start_time.
const val CHAT_REPLAY_WINDOW_MS = 5_000L
const val CHAT_MAX_MESSAGES = 200

// Live chat keeps more than it shows: messages newer than the video frame are
// held back, and they must not push the visible ones out of the buffer.
const val LIVE_CHAT_BUFFER = 600

private val chatWindowFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC)

// The replay window containing a playback position.
fun replayWindowStart(positionMs: Long): Long =
    (positionMs.coerceAtLeast(0) / CHAT_REPLAY_WINDOW_MS) * CHAT_REPLAY_WINDOW_MS

fun formatChatWindowStart(epochMs: Long): String =
    chatWindowFormat.format(Instant.ofEpochMilli(epochMs))

// Merge new messages into the list: de-duplicated by id, sorted by time,
// capped to the newest messages.
fun mergeChatMessages(
    existing: List<ChatMessage>,
    incoming: List<ChatMessage>,
    limit: Int = CHAT_MAX_MESSAGES,
): List<ChatMessage> {
    if (incoming.isEmpty()) return existing
    val byId = existing.associateBy { it.id }.toMutableMap()
    for (message in incoming) byId[message.id] = message
    val sorted = byId.values.sortedWith(
        compareBy<ChatMessage> { it.createdAtEpochMs ?: Long.MAX_VALUE }.thenBy { it.id },
    )
    return sorted.takeLast(limit)
}

@Singleton
class ChatRepository @Inject constructor(
    private val kickChat: KickChat,
    private val sevenTv: SevenTv,
) {
    // Newest messages, following the cursor back until a page overlaps what is
    // already known, so a busy chat (more than one page between polls) loses
    // nothing. The common case is a single request, as before.
    suspend fun liveMessagesSince(
        channelId: Long,
        knownIds: Set<String>,
        maxPages: Int = 3,
    ): Result<List<ChatMessage>> = runCatching {
        var merged: List<ChatMessage> = emptyList()
        var cursor: String? = null
        repeat(maxPages) {
            val page = kickChat.messagesPage(channelId, cursor).getOrThrow()
            merged = mergeChatMessages(merged, page.messages, LIVE_CHAT_BUFFER)
            cursor = page.nextCursor
            if (cursor == null || page.messages.isEmpty() || page.messages.any { it.id in knownIds }) {
                return@runCatching merged
            }
        }
        merged
    }

    // Recent history for a live channel: follows the cursor over several pages
    // so the panel opens full instead of with a single 25-message page.
    suspend fun liveHistory(channelId: Long, pages: Int = 4): Result<List<ChatMessage>> =
        runCatching {
            var merged: List<ChatMessage> = emptyList()
            var cursor: String? = null
            repeat(pages) {
                val page = kickChat.messagesPage(channelId, cursor).getOrThrow()
                merged = mergeChatMessages(merged, page.messages, LIVE_CHAT_BUFFER)
                cursor = page.nextCursor
                if (cursor == null || page.messages.isEmpty()) return@runCatching merged
            }
            merged
        }

    // The message pinned in a live channel's chat, or null when none.
    suspend fun pinnedMessage(channelId: Long): Result<ChatMessage?> =
        kickChat.messagesPage(channelId, null).map { it.pinned }

    suspend fun replayWindow(
        channelId: Long,
        anchorEpochMs: Long,
        windowStartMs: Long,
    ): Result<List<ChatMessage>> =
        kickChat.messages(channelId, formatChatWindowStart(anchorEpochMs + windowStartMs))

    // Global emotes plus the channel's own set (channel wins on name clash).
    // A missing 7TV account just means global emotes only; cached per call site.
    suspend fun emotes(userId: Long): Map<String, String> {
        val global = sevenTv.globalEmotes().getOrDefault(emptyMap())
        if (userId <= 0) return global
        val channel = sevenTv.channelEmotes(userId).getOrDefault(emptyMap())
        return global + channel
    }
}
