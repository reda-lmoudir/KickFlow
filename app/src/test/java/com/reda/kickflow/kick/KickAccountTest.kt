package com.reda.kickflow.kick

import com.reda.kickflow.data.auth.KickSession
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KickAccountTest {

    private val session = KickSession(
        token = "12345|abc",
        cookieHeader = "session_token=12345%7Cabc; XSRF-TOKEN=x%3D; cf_clearance=zzz",
        userAgent = "Mozilla/5.0 test-agent",
    )

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun client(engine: MockEngine) = HttpClient(engine) {
        install(ContentNegotiation) { json(kickJson) }
    }

    @Test
    fun theSessionIsSentWithEveryRequest() = runBlocking {
        val seen = mutableListOf<io.ktor.http.Headers>()
        val engine = MockEngine { request ->
            seen += request.headers
            assertEquals("/api/v2/channels/followed", request.url.encodedPath)
            respond("""{"channels": [{"channel_slug": "alpha", "is_live": false}]}""", HttpStatusCode.OK, jsonHeaders)
        }
        val result = KickAccount(client(engine)).followedChannels(session)

        assertEquals(listOf("alpha"), result.getOrThrow().map { it.slug })
        val headers = seen.single()
        assertEquals("Bearer 12345|abc", headers[HttpHeaders.Authorization])
        assertEquals(session.cookieHeader, headers[HttpHeaders.Cookie])
        assertEquals("Mozilla/5.0 test-agent", headers[HttpHeaders.UserAgent])
        assertEquals("x=", headers["X-XSRF-TOKEN"])
    }

    @Test
    fun pagesAreFollowedUntilTheCursorEnds() = runBlocking {
        val cursors = mutableListOf<String?>()
        val engine = MockEngine { request ->
            val cursor = request.url.parameters["cursor"]
            cursors += cursor
            val body = when (cursor) {
                null -> """{"channels": [{"channel_slug": "a"}, {"channel_slug": "b"}], "nextCursor": 2}"""
                "2" -> """{"channels": [{"channel_slug": "c"}], "nextCursor": null}"""
                else -> """{"channels": []}"""
            }
            respond(body, HttpStatusCode.OK, jsonHeaders)
        }
        val result = KickAccount(client(engine)).followedChannels(session).getOrThrow()

        assertEquals(listOf("a", "b", "c"), result.map { it.slug })
        assertEquals(listOf<String?>(null, "2"), cursors)
    }

    @Test
    fun aRepeatedCursorDoesNotLoopForever() = runBlocking {
        var calls = 0
        val engine = MockEngine {
            calls++
            respond("""{"channels": [{"channel_slug": "a$calls"}], "nextCursor": "same"}""", HttpStatusCode.OK, jsonHeaders)
        }
        val result = KickAccount(client(engine)).followedChannels(session).getOrThrow()

        assertEquals(2, calls)
        assertEquals(2, result.size)
    }

    @Test
    fun unauthorizedIsReportedAsHttp401() = runBlocking {
        val engine = MockEngine {
            respond("""{"message": "Unauthenticated."}""", HttpStatusCode.Unauthorized, jsonHeaders)
        }
        val failure = KickAccount(client(engine)).followedChannels(session).exceptionOrNull()

        assertTrue(failure is KickException)
        assertEquals(KickError.Http(401), (failure as KickException).error)
    }

    @Test
    fun cloudflareBlockIsReportedAsHttp403() = runBlocking {
        val engine = MockEngine { respondError(HttpStatusCode.Forbidden) }
        val failure = KickAccount(client(engine)).currentUser(session).exceptionOrNull()

        assertEquals(KickError.Http(403), (failure as KickException).error)
    }

    @Test
    fun currentUserNamesTheAccount() = runBlocking {
        val engine = MockEngine { request ->
            assertEquals("/api/v1/user", request.url.encodedPath)
            respond("""{"id": 9, "username": "reda"}""", HttpStatusCode.OK, jsonHeaders)
        }
        assertEquals("reda", KickAccount(client(engine)).currentUser(session).getOrThrow().username)
    }
}
