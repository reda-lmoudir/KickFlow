package com.reda.kickflow.kick

import com.reda.kickflow.kick.models.parseAccountFollowed
import com.reda.kickflow.kick.models.parseAccountUser
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountFollowedParsingTest {

    private fun parse(json: String) = parseAccountFollowed(Json.parseToJsonElement(json))

    @Test
    fun flatChannelsWrapperWithLiveAndOfflineEntries() {
        val page = parse(
            """
            {
              "channels": [
                {"is_live": true, "profile_picture": "https://img/a.webp", "channel_slug": "alpha",
                 "viewer_count": 1500, "category_name": "Just Chatting",
                 "user_username": "Alpha", "session_title": "Hello world"},
                {"is_live": false, "profile_picture": null, "channel_slug": "beta",
                 "viewer_count": 0, "user_username": "Beta"}
              ],
              "nextCursor": 20
            }
            """,
        )
        assertEquals(listOf("alpha", "beta"), page.channels.map { it.slug })
        val alpha = page.channels[0]
        assertEquals("Alpha", alpha.username)
        assertEquals("https://img/a.webp", alpha.avatarUrl)
        assertEquals(true, alpha.isLive)
        assertEquals(1500L, alpha.viewerCount)
        assertEquals("Just Chatting", alpha.categoryName)
        assertEquals("Hello world", alpha.title)
        val beta = page.channels[1]
        assertEquals(false, beta.isLive)
        assertNull(beta.avatarUrl)
        assertEquals("20", page.nextCursor)
    }

    @Test
    fun bareArrayWithNestedLivestreamObject() {
        val page = parse(
            """
            [
              {"slug": "gamma", "id": 77, "user": {"username": "Gamma", "profile_pic": "https://img/g.webp"},
               "livestream": {"is_live": true, "viewer_count": 42, "session_title": "Playing",
                              "categories": [{"name": "Valorant"}]}},
              {"slug": "delta", "user": {"username": "Delta"}, "livestream": null}
            ]
            """,
        )
        assertEquals(2, page.channels.size)
        val gamma = page.channels[0]
        assertEquals("Gamma", gamma.username)
        assertEquals("https://img/g.webp", gamma.avatarUrl)
        assertEquals(77L, gamma.channelId)
        assertEquals(true, gamma.isLive)
        assertEquals(42L, gamma.viewerCount)
        assertEquals("Valorant", gamma.categoryName)
        assertEquals(false, page.channels[1].isLive)
        assertNull(page.nextCursor)
    }

    @Test
    fun liveStateIsUnknownWhenKickDoesNotSayAndDefaultsToTheSlugForTheName() {
        val page = parse("""{"data": {"channels": [{"channel_slug": "epsilon"}]}}""")
        val epsilon = page.channels.single()
        assertNull(epsilon.isLive)
        assertEquals("epsilon", epsilon.username)
    }

    @Test
    fun entriesWithoutASlugAndDuplicatesAreDropped() {
        val page = parse(
            """
            {"channels": [
              {"user_username": "NoSlug"},
              "not an object",
              {"channel_slug": "Zeta"},
              {"channel_slug": "zeta"}
            ]}
            """,
        )
        assertEquals(listOf("Zeta"), page.channels.map { it.slug })
    }

    @Test
    fun nullOrBlankCursorMeansNoMorePages() {
        assertNull(parse("""{"channels": [], "nextCursor": null}""").nextCursor)
        assertNull(parse("""{"channels": [], "nextCursor": ""}""").nextCursor)
        assertEquals("abc", parse("""{"channels": [], "next_cursor": "abc"}""").nextCursor)
    }

    @Test
    fun unknownShapesGiveAnEmptyPage() {
        assertTrue(parse("""{"message": "Unauthenticated."}""").channels.isEmpty())
        assertTrue(parse("42").channels.isEmpty())
    }

    @Test
    fun accountUserIsReadLeniently() {
        val user = parseAccountUser(
            Json.parseToJsonElement("""{"id": 1, "username": "reda", "profilepic": "https://img/me.webp"}"""),
        )
        assertEquals("reda", user.username)
        assertEquals("https://img/me.webp", user.avatarUrl)

        val empty = parseAccountUser(Json.parseToJsonElement("[]"))
        assertNull(empty.username)
        assertNull(empty.avatarUrl)
    }
}
