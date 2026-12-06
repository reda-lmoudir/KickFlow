package com.reda.kickflow.kick

import com.reda.kickflow.kick.models.parseChannelSearch
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelSearchParsingTest {

    private fun parse(json: String) = parseChannelSearch(Json.parseToJsonElement(json))

    @Test
    fun parsesChannelsWrappedInObject() {
        val results = parse(
            """
            {"channels": [
              {"slug": "xqc", "isLive": true, "verified": true,
               "user": {"username": "xQc", "profile_pic": "https://files.kick.com/xqc.webp"}},
              {"slug": "rustyloot", "is_live": false, "verified": false,
               "user": {"username": "rustyloot", "profile_pic": null}}
            ]}
            """.trimIndent(),
        )
        assertEquals(2, results.size)
        assertEquals("xqc", results[0].slug)
        assertEquals("xQc", results[0].username)
        assertEquals("https://files.kick.com/xqc.webp", results[0].avatarUrl)
        assertTrue(results[0].isLive)
        assertTrue(results[0].verified)
        assertFalse(results[1].isLive)
        assertNull(results[1].avatarUrl)
    }

    @Test
    fun parsesTopLevelArrayWithFlatFields() {
        val results = parse("""[{"slug": "westcol", "username": "Westcol", "isLive": false}]""")
        assertEquals(1, results.size)
        assertEquals("Westcol", results[0].username)
    }

    @Test
    fun unwrapsDocumentEntries() {
        val results = parse("""{"hits": [{"document": {"slug": "lacobraaa", "name": "LACOBRAAA"}}]}""")
        assertEquals("lacobraaa", results.single().slug)
        assertEquals("LACOBRAAA", results.single().username)
    }

    @Test
    fun verifiedObjectCountsAsVerified() {
        val results = parse("""{"channels": [{"slug": "a", "verified": {"id": 1}}, {"slug": "b", "verified": null}]}""")
        assertTrue(results[0].verified)
        assertFalse(results[1].verified)
    }

    @Test
    fun livestreamObjectMeansLiveWhenNoFlag() {
        val results = parse("""{"channels": [{"slug": "a", "livestream": {"id": 1}}, {"slug": "b", "livestream": null}]}""")
        assertTrue(results[0].isLive)
        assertFalse(results[1].isLive)
    }

    @Test
    fun dropsBannedMissingSlugAndDuplicates() {
        val results = parse(
            """
            {"channels": [
              {"slug": "ok"},
              {"slug": "ok"},
              {"slug": "gone", "is_banned": true},
              {"username": "noslug"},
              "not-an-object"
            ]}
            """.trimIndent(),
        )
        assertEquals(listOf("ok"), results.map { it.slug })
    }

    @Test
    fun unknownShapesGiveEmptyList() {
        assertTrue(parse("""{"something": "else"}""").isEmpty())
        assertTrue(parse("null").isEmpty())
        assertTrue(parse("""{"channels": []}""").isEmpty())
    }
}
