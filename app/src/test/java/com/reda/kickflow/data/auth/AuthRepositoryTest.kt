package com.reda.kickflow.data.auth

import com.reda.kickflow.kick.KickAccount
import com.reda.kickflow.kick.kickJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private class PlainCipher : SecretCipher {
    override fun encrypt(plain: ByteArray) = plain
    override fun decrypt(data: ByteArray) = data
}

class AuthRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val loggedInCookies = "session_token=12345%7Cabc; cf_clearance=zzz"
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun store() = SessionStore(File(folder.root, "session.bin"), PlainCipher())

    private fun repository(store: SessionStore, handler: (String) -> Pair<HttpStatusCode, String>): AuthRepository {
        val engine = MockEngine { request ->
            val (status, body) = handler(request.url.encodedPath)
            respond(body, status, jsonHeaders)
        }
        val client = HttpClient(engine) { install(ContentNegotiation) { json(kickJson) } }
        return AuthRepository(store, KickAccount(client))
    }

    private suspend fun AuthRepository.settled(): AuthState =
        withTimeout(5_000) { state.first { it !is AuthState.Unknown } }

    @Test
    fun startsSignedOutWithoutAStoredSession() = runBlocking {
        val repo = repository(store()) { HttpStatusCode.OK to "{}" }
        assertEquals(AuthState.SignedOut(), repo.settled())
    }

    @Test
    fun aStoredSessionSignsTheUserInAtStartup() = runBlocking {
        val store = store()
        val saved = KickSession("t", "session_token=t", "ua", username = "reda")
        store.save(saved)

        val repo = repository(store) { HttpStatusCode.OK to "{}" }
        assertEquals(AuthState.SignedIn(saved), repo.settled())
    }

    @Test
    fun cookiesWithoutASessionDoNotSignIn() = runBlocking {
        val repo = repository(store()) { HttpStatusCode.OK to """{"username": "reda"}""" }
        repo.settled()

        assertEquals(SignInResult.NOT_SIGNED_IN, repo.signIn("kick_session=a; XSRF-TOKEN=b", "ua"))
        assertEquals(AuthState.SignedOut(), repo.state.value)
    }

    @Test
    fun aValidLoginIsStoredAndRemembersTheUsername() = runBlocking {
        val store = store()
        val repo = repository(store) { path ->
            assertEquals("/api/v1/user", path)
            HttpStatusCode.OK to """{"username": "reda"}"""
        }
        repo.settled()

        assertEquals(SignInResult.SUCCESS, repo.signIn(loggedInCookies, "ua"))

        val state = repo.state.value as AuthState.SignedIn
        assertEquals("12345|abc", state.session.token)
        assertEquals("reda", state.session.username)
        assertEquals(state.session, store.load())
    }

    @Test
    fun kickRejectingTheSessionMeansTheUserIsNotLoggedInYet() = runBlocking {
        val store = store()
        val repo = repository(store) { HttpStatusCode.Unauthorized to """{"message": "Unauthenticated."}""" }
        repo.settled()

        assertEquals(SignInResult.NOT_SIGNED_IN, repo.signIn(loggedInCookies, "ua"))
        assertEquals(AuthState.SignedOut(), repo.state.value)
        assertNull(store.load())
    }

    @Test
    fun aKickOutageDoesNotThrowAwayAGoodLogin() = runBlocking {
        val repo = repository(store()) { HttpStatusCode.InternalServerError to "{}" }
        repo.settled()

        assertEquals(SignInResult.SUCCESS, repo.signIn(loggedInCookies, "ua"))
        assertTrue(repo.state.value is AuthState.SignedIn)
    }

    @Test
    fun anExpiredSessionIsDroppedWhenFollowsAreLoaded() = runBlocking {
        val store = store()
        store.save(KickSession("t", "session_token=t", "ua"))
        val repo = repository(store) { HttpStatusCode.Unauthorized to "{}" }
        repo.settled()

        assertTrue(repo.followedChannels().isFailure)
        assertEquals(AuthState.SignedOut(sessionExpired = true), repo.state.value)
        assertNull(store.load())
    }

    @Test
    fun otherFailuresKeepTheSession() = runBlocking {
        val store = store()
        store.save(KickSession("t", "session_token=t", "ua"))
        val repo = repository(store) { HttpStatusCode.Forbidden to "{}" }
        repo.settled()

        assertTrue(repo.followedChannels().isFailure)
        assertTrue(repo.state.value is AuthState.SignedIn)
    }

    @Test
    fun signOutForgetsTheSession() = runBlocking {
        val store = store()
        store.save(KickSession("t", "session_token=t", "ua"))
        val repo = repository(store) { HttpStatusCode.OK to "{}" }
        repo.settled()

        repo.signOut()

        assertEquals(AuthState.SignedOut(), repo.state.value)
        assertNull(store.load())
        assertFalse(File(folder.root, "session.bin").exists())
    }

    @Test
    fun signedOutUsersGetNoAccountChannelsAndNoRequests() = runBlocking {
        var requests = 0
        val repo = repository(store()) { requests++; HttpStatusCode.OK to "{}" }
        repo.settled()

        assertTrue(repo.followedChannels().getOrThrow().isEmpty())
        assertEquals(0, requests)
    }
}
