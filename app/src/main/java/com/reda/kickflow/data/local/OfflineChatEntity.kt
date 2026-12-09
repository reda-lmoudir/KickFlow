package com.reda.kickflow.data.local

import androidx.room.Entity
import androidx.room.Index
import com.reda.kickflow.kick.models.ChatMessage

// One stored replay-chat message of a downloaded VOD. The message id is
// unique per channel, so (videoId, id) is the key; the time index is what
// playback queries: every message at or before the current position.
@Entity(
    tableName = "offline_chat_messages",
    primaryKeys = ["videoId", "id"],
    indices = [Index(value = ["videoId", "createdAtEpochMs"])],
)
data class OfflineChatMessageEntity(
    val videoId: Long,
    val id: String,
    val createdAtEpochMs: Long,
    val username: String,
    val colorHex: String?,
    val content: String,
    // Badge types, comma-joined ("moderator,vip"); empty when none.
    val badges: String = "",
    val replyToUsername: String? = null,
    val replyToContent: String? = null,
)

// A replay window (5s) fully downloaded for a VOD. Windows are the resume
// unit: a chat download interrupted halfway re-fetches only the windows
// missing from this table.
@Entity(
    tableName = "offline_chat_windows",
    primaryKeys = ["videoId", "windowStartMs"],
)
data class OfflineChatWindowEntity(
    val videoId: Long,
    val windowStartMs: Long,
)

// A message without a timestamp cannot be synced to a playback position,
// so it is not stored at all.
fun ChatMessage.toOfflineEntity(videoId: Long): OfflineChatMessageEntity? {
    val at = createdAtEpochMs ?: return null
    return OfflineChatMessageEntity(
        videoId = videoId,
        id = id,
        createdAtEpochMs = at,
        username = username,
        colorHex = colorHex,
        content = content,
        badges = badges.joinToString(","),
        replyToUsername = replyToUsername,
        replyToContent = replyToContent,
    )
}

fun OfflineChatMessageEntity.toChatMessage(): ChatMessage = ChatMessage(
    id = id,
    username = username,
    colorHex = colorHex,
    content = content,
    createdAtEpochMs = createdAtEpochMs,
    badges = badges.split(",").filter { it.isNotBlank() },
    replyToUsername = replyToUsername,
    replyToContent = replyToContent,
)
