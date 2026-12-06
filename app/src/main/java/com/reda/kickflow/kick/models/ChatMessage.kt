package com.reda.kickflow.kick.models

import com.reda.kickflow.kick.kickJson
import com.reda.kickflow.kick.parseKickTimestamp
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

// Chat messages from GET /api/v2/channels/{channelId}/messages. The same
// endpoint serves live history (no start_time) and VOD replay (start_time):
// replay returns the ~5s window starting at the requested time.
@Serializable
data class ChatMessagesResponse(
    val data: ChatMessagesData = ChatMessagesData(),
)

@Serializable
data class ChatMessagesData(
    val messages: List<ChatMessageDto> = emptyList(),
    val cursor: String? = null,
    // The message the streamer/moderators pinned, or null/absent when none.
    // Kept as raw JSON: its exact shape is undocumented, so it is decoded
    // leniently (and never allowed to break the regular messages).
    @SerialName("pinned_message")
    val pinnedMessage: JsonElement? = null,
)

@Serializable
data class ChatMessageDto(
    val id: String,
    val content: String? = null,
    val type: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    val sender: ChatSenderDto? = null,
    // Reply info lives here (original_sender / original_message). Raw JSON:
    // Kick sends it as an object on REST and sometimes as a JSON string.
    val metadata: JsonElement? = null,
)

@Serializable
data class ChatSenderDto(
    val username: String? = null,
    val identity: ChatIdentityDto? = null,
)

@Serializable
data class ChatIdentityDto(
    val color: String? = null,
    val badges: List<ChatBadgeDto> = emptyList(),
)

@Serializable
data class ChatBadgeDto(
    val type: String? = null,
    val text: String? = null,
)

data class ChatMessage(
    val id: String,
    val username: String,
    val colorHex: String?,
    val content: String,
    val createdAtEpochMs: Long?,
    // Badge types as Kick names them ("moderator", "vip", "subscriber", ...).
    val badges: List<String> = emptyList(),
    // Set when the message is a reply: who it answers and what they said.
    val replyToUsername: String? = null,
    val replyToContent: String? = null,
)

// Only plain chat messages render; other types (rewards, gifts, ...) are skipped.
fun ChatMessageDto.toDomain(): ChatMessage? {
    if (type != "message") return null
    val text = content?.takeIf { it.isNotBlank() } ?: return null
    val name = sender?.username?.takeIf { it.isNotBlank() } ?: return null
    val reply = replyInfo(metadata)
    return ChatMessage(
        id = id,
        username = name,
        colorHex = sender.identity?.color,
        content = text,
        createdAtEpochMs = parseKickTimestamp(createdAt),
        badges = sender.identity?.badges.orEmpty().mapNotNull { it.type?.takeIf(String::isNotBlank) },
        replyToUsername = reply?.first,
        replyToContent = reply?.second,
    )
}

// (username, content) of the message a reply answers; null for a normal
// message or any metadata shape that does not carry a reply.
internal fun replyInfo(metadata: JsonElement?): Pair<String, String>? {
    val obj = metadataObject(metadata) ?: return null
    val sender = (obj["original_sender"] as? JsonObject)?.get("username")
        ?.let { (it as? JsonPrimitive)?.contentOrNull }?.takeIf { it.isNotBlank() }
    val content = (obj["original_message"] as? JsonObject)?.get("content")
        ?.let { (it as? JsonPrimitive)?.contentOrNull }?.takeIf { it.isNotBlank() }
    return if (sender != null && content != null) sender to content else null
}

private fun metadataObject(metadata: JsonElement?): JsonObject? = when {
    metadata == null || metadata is JsonNull -> null
    metadata is JsonObject -> metadata
    // Sometimes a JSON document inside a string.
    metadata is JsonPrimitive && metadata.isString ->
        runCatching { kickJson.parseToJsonElement(metadata.content).jsonObject }.getOrNull()
    else -> null
}

// The pinned message of a channel's chat. It arrives as {"message": {...}, ...}
// (or, defensively, as the message itself); a pin is shown whatever its type,
// so only content and sender are required. Never throws.
fun parsePinnedMessage(element: JsonElement?): ChatMessage? {
    if (element == null || element is JsonNull || element !is JsonObject) return null
    return runCatching {
        val inner = (element["message"] as? JsonObject) ?: element
        val dto = kickJson.decodeFromJsonElement(ChatMessageDto.serializer(), inner)
        val text = dto.content?.takeIf { it.isNotBlank() } ?: return@runCatching null
        val name = dto.sender?.username?.takeIf { it.isNotBlank() } ?: return@runCatching null
        ChatMessage(
            id = dto.id,
            username = name,
            colorHex = dto.sender.identity?.color,
            content = text,
            createdAtEpochMs = parseKickTimestamp(dto.createdAt),
            badges = dto.sender.identity?.badges.orEmpty().mapNotNull { it.type?.takeIf(String::isNotBlank) },
        )
    }.getOrNull()
}

// 7TV emote sets: the host URL plus "/2x.webp" is the emote image.
// Global set: GET /v3/emote-sets/global. Channel set: GET /v3/users/kick/{userId}
// (404 when the channel has no 7TV account — global emotes still apply).
@Serializable
data class SevenTvEmoteSetDto(
    val emotes: List<SevenTvEmoteDto> = emptyList(),
)

@Serializable
data class SevenTvEmoteDto(
    val name: String? = null,
    val data: SevenTvEmoteDataDto? = null,
)

@Serializable
data class SevenTvEmoteDataDto(
    val host: SevenTvEmoteHostDto? = null,
)

@Serializable
data class SevenTvEmoteHostDto(
    val url: String? = null,
)

@Serializable
data class SevenTvUserDto(
    @SerialName("emote_set")
    val emoteSet: SevenTvEmoteSetDto? = null,
)

// Name -> image URL, skipping emotes without a usable name or host.
fun SevenTvEmoteSetDto.toEmoteMap(): Map<String, String> =
    emotes.mapNotNull { emote ->
        val name = emote.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val host = emote.data?.host?.url?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val url = "https:${host.trimEnd('/')}/2x.webp"
        name to url
    }.toMap()
