package com.reda.kickflow.kick

import com.reda.kickflow.kick.models.SevenTvEmoteSetDto
import com.reda.kickflow.kick.models.SevenTvUserDto
import com.reda.kickflow.kick.models.toEmoteMap
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import javax.inject.Inject
import javax.inject.Singleton

// 7TV emotes (name -> image URL). A channel without a 7TV account answers 404
// on the user lookup; that is not an error, it just means global emotes only.
@Singleton
class SevenTv @Inject constructor(
    private val httpClient: HttpClient,
) {
    suspend fun globalEmotes(): Result<Map<String, String>> = kickRequest {
        httpClient.get(KickEndpoints.sevenTvGlobalEmotes())
            .body<SevenTvEmoteSetDto>().toEmoteMap()
    }

    suspend fun channelEmotes(userId: Long): Result<Map<String, String>> = kickRequest {
        httpClient.get(KickEndpoints.sevenTvUser(userId))
            .body<SevenTvUserDto>().emoteSet?.toEmoteMap().orEmpty()
    }
}
