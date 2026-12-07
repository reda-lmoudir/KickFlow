package com.reda.kickflow.kick

import com.reda.kickflow.data.local.FollowedChannelEntity
import com.reda.kickflow.data.repository.FollowedChannelStatus
import com.reda.kickflow.kick.models.AccountFollow
import com.reda.kickflow.kick.models.parseAccountFollows
import com.reda.kickflow.ui.screens.mergeFollowing
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountFollowsTest {

    private val sample = """
        {
          "nextCursor": 5,
          "channels": [
            {
              "is_live": true,
              "profile_picture": "https://files.kick.com/a.webp",
              "channel_slug": "knut",
              "viewer_count": 151,
              "category_name": "IRL",
              "user_username": "Knut",
              "session_title": "Expo day"
            },
            {
              "is_live": false,
              "profile_picture": "https://files.kick.com/b.webp",
              "channel_slug": "anxstasia",
              "viewer_count": 0,
              "category_name": "",
              "user_username": "anxstasia",
              "session_title": null
            },
            { "is_live": true, "user_username": "no slug" }
          ]
        }
    """.trimIndent()

    @Test
    fun parsesLiveAndOfflineChannelsAndTheCursor() {
        val page = parseAccountFollows(Json.parseToJsonElement(sample))
        assertEquals(5L, page.nextCursor)
        assertEquals(listOf("knut", "anxstasia"), page.channels.map { it.slug })

        val live = page.channels[0]
        assertTrue(live.isLive)
        assertEquals("Knut", live.name)
        assertEquals("Expo day", live.title)
        assertEquals("IRL", live.categoryName)
        assertEquals(151L, live.viewerCount)

        val offline = page.channels[1]
        assertFalse(offline.isLive)
        assertNull(offline.title)
        assertNull(offline.categoryName)
    }

    @Test
    fun emptyOrUnexpectedAnswersGiveAnEmptyPage() {
        val empty = parseAccountFollows(Json.parseToJsonElement("""{"nextCursor":null,"channels":[]}"""))
        assertTrue(empty.channels.isEmpty())
        assertNull(empty.nextCursor)
        assertTrue(parseAccountFollows(Json.parseToJsonElement("\"nope\"")).channels.isEmpty())
    }

    @Test
    fun followedChannelsUrl() {
        assertEquals("https://kick.com/api/v2/channels/followed", KickEndpoints.followedChannels())
        assertEquals(
            "https://kick.com/api/v2/channels/followed?cursor=5",
            KickEndpoints.followedChannels(cursor = 5),
        )
    }

    // ---- merging with the follows made inside the app ----

    private fun local(slug: String) = FollowedChannelStatus(
        channel = FollowedChannelEntity(
            slug = slug, channelId = 1, displayName = slug, avatarUrl = null, followedAtEpochMs = 0,
        ),
        live = null,
    )

    private fun account(slug: String, live: Boolean, viewers: Long = 0, category: String? = null) =
        AccountFollow(
            slug = slug, name = slug, avatarUrl = null, isLive = live,
            title = if (live) "title" else null, categoryName = category, viewerCount = viewers,
        )

    @Test
    fun accountChannelsAreMergedWithLocalOnesWithoutDuplicates() {
        val merged = mergeFollowing(
            local = listOf(local("Alpha"), local("zed")),
            account = listOf(account("alpha", live = true, viewers = 5, category = "IRL"), account("beta", live = false, category = "")),
        )
        assertEquals(listOf("alpha", "beta", "zed"), merged.map { it.slug })
        assertTrue(merged[0].isLive)
        assertEquals("IRL", merged[0].categoryName)
        assertEquals(5L, merged[0].viewerCount)
        assertNull(merged[1].categoryName)
    }

    @Test
    fun liveChannelsComeFirstMostViewedFirst() {
        val merged = mergeFollowing(
            local = emptyList(),
            account = listOf(
                account("off", live = false),
                account("small", live = true, viewers = 10),
                account("big", live = true, viewers = 900),
            ),
        )
        assertEquals(listOf("big", "small", "off"), merged.map { it.slug })
    }

    @Test
    fun withoutAnAccountOnlyLocalFollowsShow() {
        val merged = mergeFollowing(local = listOf(local("b"), local("a")))
        assertEquals(listOf("a", "b"), merged.map { it.slug })
    }

    // ---- the authenticated request ----


    @Test
    fun followedChannelsPagesThroughTheCursorAndSendsTheBearerToken() = runBlocking {
        val seen = mutableListOf<String?>()
        val client = HttpClient(
            MockEngine { request ->
                assertEquals("Bearer tok", request.headers[HttpHeaders.Authorization])
                val cursor = request.url.parameters["cursor"]
                seen += cursor
                val body = if (cursor == null) {
                    """{"nextCursor":2,"channels":[{"channel_slug":"one","user_username":"One","is_live":false}]}"""
                } else {
                    """{"nextCursor":null,"channels":[{"channel_slug":"two","user_username":"Two","is_live":true,"viewer_count":3}]}"""
                }
                respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            },
        ) { install(ContentNegotiation) { json(kickJson) } }

        val result = KickAccountApi(client).followedChannels("tok")
        assertEquals(listOf("one", "two"), result.getOrThrow().map { it.slug })
        assertEquals(listOf<String?>(null, "2"), seen)
    }

    @Test
    fun aCursorThatDoesNotAdvanceStopsThePaging() = runBlocking {
        var calls = 0
        val client = HttpClient(
            MockEngine {
                calls++
                respond(
                    """{"nextCursor":1,"channels":[{"channel_slug":"same","user_username":"Same"}]}""",
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, "application/json"),
                )
            },
        ) { install(ContentNegotiation) { json(kickJson) } }

        val result = KickAccountApi(client).followedChannels("tok")
        assertEquals(listOf("same"), result.getOrThrow().map { it.slug })
        assertEquals(2, calls)
    }

    @Test
    fun unauthorizedIsReportedWithItsStatus() = runBlocking {
        val client = HttpClient(
            MockEngine {
                respond(
                    """{"message":"Unauthenticated."}""",
                    HttpStatusCode.Unauthorized,
                    headersOf(HttpHeaders.ContentType, "application/json"),
                )
            },
        ) { install(ContentNegotiation) { json(kickJson) } }

        val error = KickAccountApi(client).followedChannels("bad").exceptionOrNull()
        assertEquals(401, error?.httpStatus)
    }

    @Test
    fun blockedIsNotMistakenForAnExpiredSession() = runBlocking {
        val client = HttpClient(
            MockEngine { respond("blocked", HttpStatusCode.Forbidden) },
        ) { install(ContentNegotiation) { json(kickJson) } }

        val error = KickAccountApi(client).followedChannels("tok").exceptionOrNull()
        assertEquals(403, error?.httpStatus)
    }
}
