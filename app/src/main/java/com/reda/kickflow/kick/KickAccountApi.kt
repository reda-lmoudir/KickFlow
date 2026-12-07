package com.reda.kickflow.kick

import com.reda.kickflow.kick.models.AccountFollow
import com.reda.kickflow.kick.models.parseAccountFollows
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

const val MAX_FOLLOW_PAGES = 30

// Calls that need the viewer's Kick session. The token is sent only as the
// Authorization header and never logged or put in a URL.
@Singleton
class KickAccountApi @Inject constructor(
    private val httpClient: HttpClient,
) {
    // Every channel the account follows (all pages, up to maxPages). A
    // non-2xx answer is a failure: 401 means the session is no longer valid.
    suspend fun followedChannels(
        token: String,
        maxPages: Int = MAX_FOLLOW_PAGES,
    ): Result<List<AccountFollow>> = kickRequest {
        val all = LinkedHashMap<String, AccountFollow>()
        var cursor: Long? = null
        var pages = 0
        while (pages < maxPages) {
            pages++
            val page = parseAccountFollows(
                getAuthed(KickEndpoints.followedChannels(cursor), token).body<JsonElement>(),
            )
            page.channels.forEach { all.putIfAbsent(it.slug.lowercase(), it) }
            val next = page.nextCursor ?: break
            if (next == cursor) break
            cursor = next
        }
        all.values.toList()
    }

    // Best effort: only used to show "Signed in as ..."; any failure is null.
    suspend fun username(token: String): String? = kickRequest {
        val root = getAuthed(KickEndpoints.currentUser(), token).body<JsonElement>()
        ((root as? JsonObject)?.get("username") as? JsonPrimitive)?.contentOrNull
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private suspend fun getAuthed(url: String, token: String): HttpResponse {
        val response = httpClient.get(url) {
            header(HttpHeaders.Authorization, "Bearer $token")
            header(HttpHeaders.Accept, "application/json")
            header("x-app-platform", "web")
        }
        if (!response.status.isSuccess()) {
            throw KickException(KickError.Http(response.status.value))
        }
        return response
    }
}
