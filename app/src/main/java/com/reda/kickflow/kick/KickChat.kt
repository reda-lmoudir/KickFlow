package com.reda.kickflow.kick

import com.reda.kickflow.kick.models.ChatMessage
import com.reda.kickflow.kick.models.ChatMessagesResponse
import com.reda.kickflow.kick.models.parsePinnedMessage
import com.reda.kickflow.kick.models.toDomain
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import javax.inject.Inject
import javax.inject.Singleton

// Live chat is read from the messages endpoint: Kick's Centrifugo socket is not
// reachable from this environment (and no token endpoint exists for it), so the
// app polls this endpoint instead — it returns real messages and works for
// both live history and replay windows.
@Singleton
class KickChat @Inject constructor(
    private val httpClient: HttpClient,
) {
    suspend fun messages(
        channelId: Long,
        startTime: String? = null,
    ): Result<List<ChatMessage>> = kickRequest {
        httpClient.get(KickEndpoints.chatMessages(channelId, startTime))
            .body<ChatMessagesResponse>().data.messages.mapNotNull { it.toDomain() }
    }

    // One page of recent messages plus the cursor for the next (older) page.
    suspend fun messagesPage(
        channelId: Long,
        cursor: String? = null,
    ): Result<ChatMessagesPage> = kickRequest {
        val data = httpClient.get(KickEndpoints.chatMessages(channelId, cursor = cursor))
            .body<ChatMessagesResponse>().data
        ChatMessagesPage(
            messages = data.messages.mapNotNull { it.toDomain() },
            nextCursor = data.cursor,
            pinned = parsePinnedMessage(data.pinnedMessage),
        )
    }
}

data class ChatMessagesPage(
    val messages: List<ChatMessage>,
    val nextCursor: String?,
    // The channel's pinned message (only meaningful on the first page).
    val pinned: ChatMessage? = null,
)
