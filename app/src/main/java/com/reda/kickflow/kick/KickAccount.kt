package com.reda.kickflow.kick

import com.reda.kickflow.data.auth.KickSession
import com.reda.kickflow.data.auth.xsrfTokenFromCookies
import com.reda.kickflow.kick.models.AccountFollowedChannel
import com.reda.kickflow.kick.models.AccountUser
import com.reda.kickflow.kick.models.parseAccountFollowed
import com.reda.kickflow.kick.models.parseAccountUser
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.JsonElement

// Calls that need a signed-in Kick session. They go through the same HttpClient
// as everything else; the session is attached per request, so nothing is sent
// for a signed-out user.
@Singleton
class KickAccount @Inject constructor(
    private val httpClient: HttpClient,
) {
    // Who the session belongs to. A 401 means the session is not (or no longer) valid.
    suspend fun currentUser(session: KickSession): Result<AccountUser> = kickRequest {
        parseAccountUser(getJson(KickEndpoints.currentUser(), session))
    }

    // Every channel the account follows. Pages are followed while Kick keeps
    // handing out a new cursor (capped, and stopped on a repeated cursor, so a
    // misbehaving server cannot loop forever).
    suspend fun followedChannels(session: KickSession): Result<List<AccountFollowedChannel>> = kickRequest {
        val all = LinkedHashMap<String, AccountFollowedChannel>()
        var cursor: String? = null
        val seen = HashSet<String>()
        repeat(MAX_PAGES) {
            val page = parseAccountFollowed(getJson(KickEndpoints.followedChannels(cursor), session))
            page.channels.forEach { all.putIfAbsent(it.slug.lowercase(), it) }
            val next = page.nextCursor
            if (next == null || page.channels.isEmpty() || !seen.add(next)) return@kickRequest all.values.toList()
            cursor = next
        }
        all.values.toList()
    }

    private suspend fun getJson(url: String, session: KickSession): JsonElement {
        val response = httpClient.get(url) { authorize(session) }
        if (!response.status.isSuccess()) {
            throw KickException(KickError.Http(response.status.value))
        }
        return response.body<JsonElement>()
    }

    private fun HttpRequestBuilder.authorize(session: KickSession) {
        header(HttpHeaders.Authorization, "Bearer ${session.token}")
        header(HttpHeaders.Cookie, session.cookieHeader)
        header(HttpHeaders.UserAgent, session.userAgent)
        header(HttpHeaders.Accept, "application/json")
        header(HttpHeaders.Referrer, "https://${KickEndpoints.WEB_HOST}/")
        xsrfTokenFromCookies(session.cookieHeader)?.let { header("X-XSRF-TOKEN", it) }
    }

    private companion object {
        const val MAX_PAGES = 10
    }
}
