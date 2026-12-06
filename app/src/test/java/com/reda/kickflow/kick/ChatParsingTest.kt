package com.reda.kickflow.kick

import com.reda.kickflow.data.repository.formatChatWindowStart
import com.reda.kickflow.data.repository.mergeChatMessages
import com.reda.kickflow.data.repository.replayWindowStart
import com.reda.kickflow.kick.models.ChatMessage
import com.reda.kickflow.kick.models.ChatMessageDto
import com.reda.kickflow.kick.models.ChatSenderDto
import com.reda.kickflow.kick.models.ChatIdentityDto
import com.reda.kickflow.kick.models.SevenTvEmoteSetDto
import com.reda.kickflow.kick.models.SevenTvEmoteDto
import com.reda.kickflow.kick.models.SevenTvEmoteDataDto
import com.reda.kickflow.kick.models.SevenTvEmoteHostDto
import com.reda.kickflow.kick.models.toDomain
import com.reda.kickflow.kick.models.toEmoteMap
import com.reda.kickflow.kick.models.parsePinnedMessage
import com.reda.kickflow.kick.kickJson
import com.reda.kickflow.kick.models.ChatMessagesResponse
import com.reda.kickflow.ui.components.chatBadgeEmojis
import com.reda.kickflow.ui.components.isEmojiOnly
import com.reda.kickflow.ui.components.isJumboChat
import com.reda.kickflow.ui.components.kickEmoteUrl
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import com.reda.kickflow.ui.components.ChatSegment
import com.reda.kickflow.ui.components.tokenizeChatContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatParsingTest {

    private fun message(
        id: String = "1",
        content: String = "hello",
        type: String = "message",
        username: String = "alice",
        color: String? = "#E9113C",
        createdAt: String? = "2026-12-01T22:24:39Z",
    ) = ChatMessageDto(
        id = id,
        content = content,
        type = type,
        createdAt = createdAt,
        sender = ChatSenderDto(username = username, identity = ChatIdentityDto(color = color)),
    )

    @Test
    fun plainMessageParses() {
        val parsed = message().toDomain()
        assertEquals("1", parsed?.id)
        assertEquals("alice", parsed?.username)
        assertEquals("#E9113C", parsed?.colorHex)
        assertEquals("hello", parsed?.content)
        assertEquals(1796163879000L, parsed?.createdAtEpochMs)
    }

    @Test
    fun nonMessageTypesAreSkipped() {
        assertNull(message(type = "subscription").toDomain())
        assertNull(message(type = "gifted_subscriptions").toDomain())
    }

    @Test
    fun blankContentOrMissingSenderAreSkipped() {
        assertNull(message(content = "   ").toDomain())
        assertNull(message(username = "").toDomain())
    }

    @Test
    fun sevenTvEmoteMapBuildsImageUrls() {
        val set = SevenTvEmoteSetDto(
            emotes = listOf(
                SevenTvEmoteDto(
                    name = "SteerR",
                    data = SevenTvEmoteDataDto(
                        host = SevenTvEmoteHostDto(url = "//cdn.7tv.app/emote/01FHPDFPMG000DWASEV07BSCYM"),
                    ),
                ),
                SevenTvEmoteDto(name = "NoHost", data = null),
                SevenTvEmoteDto(name = null, data = null),
            ),
        )
        val map = set.toEmoteMap()
        assertEquals(1, map.size)
        assertEquals(
            "https://cdn.7tv.app/emote/01FHPDFPMG000DWASEV07BSCYM/2x.webp",
            map["SteerR"],
        )
    }

    @Test
    fun tokenizeFindsSevenTvEmotesByExactWord() {
        val segments = tokenizeChatContent(
            "hello SteerR world",
            mapOf("SteerR" to "https://cdn.7tv.app/emote/x/2x.webp"),
        )
        assertEquals(
            listOf(
                ChatSegment.Text("hello"),
                ChatSegment.Text(" "),
                ChatSegment.Emote("SteerR", "https://cdn.7tv.app/emote/x/2x.webp"),
                ChatSegment.Text(" "),
                ChatSegment.Text("world"),
            ),
            segments,
        )
    }

    @Test
    fun tokenizeFindsNativeEmoteTokens() {
        val segments = tokenizeChatContent("[emote:37229:OOOO] nice", emptyMap())
        assertEquals(
            listOf(
                ChatSegment.NativeEmote("OOOO", "37229"),
                ChatSegment.Text(" "),
                ChatSegment.Text("nice"),
            ),
            segments,
        )
    }

    @Test
    fun tokenizeKeepsUnknownWordsAsText() {
        val segments = tokenizeChatContent("just words", mapOf("SteerR" to "u"))
        assertEquals(
            listOf(
                ChatSegment.Text("just"),
                ChatSegment.Text(" "),
                ChatSegment.Text("words"),
            ),
            segments,
        )
    }

    @Test
    fun mergeDedupesAndSortsByTime() {
        val first = ChatMessage("1", "a", null, "one", 1000L)
        val second = ChatMessage("2", "b", null, "two", 2000L)
        val merged = mergeChatMessages(listOf(second), listOf(first, second))
        assertEquals(listOf(first, second), merged)
    }

    @Test
    fun mergeAccumulatesPagedHistory() {
        // History arrives in pages (25 each, newest first); merged pages
        // de-duplicate across page boundaries and stay time-ordered.
        val page1 = (76..100).map {
            ChatMessage(it.toString(), "a", null, "m$it", it.toLong() * 1000)
        }
        val page2 = (51..75).map {
            ChatMessage(it.toString(), "a", null, "m$it", it.toLong() * 1000)
        }
        val page3 = (26..50).map {
            ChatMessage(it.toString(), "a", null, "m$it", it.toLong() * 1000)
        }
        val merged = mergeChatMessages(
            mergeChatMessages(page1, page2),
            page3,
        )
        assertEquals(75, merged.size)
        assertEquals("26", merged.first().id)
        assertEquals("100", merged.last().id)
        // Re-fetching the same pages adds nothing.
        val again = mergeChatMessages(merged, page2)
        assertEquals(75, again.size)
    }

    @Test
    fun mergeCapsAtNewestMessages() {
        val existing = (1..250).map {
            ChatMessage(it.toString(), "a", null, "m$it", it.toLong())
        }
        val merged = mergeChatMessages(
            existing,
            listOf(ChatMessage("251", "a", null, "m251", 251L)),
        )
        assertEquals(200, merged.size)
        assertEquals("52", merged.first().id)
        assertEquals("251", merged.last().id)
    }

    @Test
    fun replayWindowStartsAlignToFiveSeconds() {
        assertEquals(0L, replayWindowStart(0L))
        assertEquals(0L, replayWindowStart(4_999L))
        assertEquals(5_000L, replayWindowStart(5_000L))
        assertEquals(5_000L, replayWindowStart(9_999L))
        assertEquals(60_000L, replayWindowStart(63_400L))
    }

    @Test
    fun chatWindowStartFormatsAsIsoUtc() {
        assertEquals("2026-12-01T22:24:39Z", formatChatWindowStart(1796163879000L))
    }

    @Test
    fun badgesAndReplyAreParsed() {
        val json = """
            {"data":{"messages":[{"id":"9","type":"message","content":"agreed",
              "created_at":"2026-12-01T22:24:39Z",
              "sender":{"username":"bob","identity":{"color":"#00FF00",
                "badges":[{"type":"moderator","text":"Moderator"},{"type":"subscriber","text":"Subscriber"}]}},
              "metadata":{"original_sender":{"id":"1","username":"alice"},
                "original_message":{"id":"5","content":"hello there"}}}]}}
        """.trimIndent()
        val parsed = kickJson.decodeFromString(ChatMessagesResponse.serializer(), json)
            .data.messages.single().toDomain()
        assertEquals(listOf("moderator", "subscriber"), parsed?.badges)
        assertEquals("alice", parsed?.replyToUsername)
        assertEquals("hello there", parsed?.replyToContent)
    }

    @Test
    fun replyMetadataAsJsonStringIsParsed() {
        val json = """
            {"data":{"messages":[{"id":"9","type":"message","content":"yes",
              "sender":{"username":"bob"},
              "metadata":"{\"original_sender\":{\"username\":\"alice\"},\"original_message\":{\"content\":\"hi\"}}"}]}}
        """.trimIndent()
        val parsed = kickJson.decodeFromString(ChatMessagesResponse.serializer(), json)
            .data.messages.single().toDomain()
        assertEquals("alice", parsed?.replyToUsername)
        assertEquals("hi", parsed?.replyToContent)
    }

    @Test
    fun messageWithoutMetadataHasNoReply() {
        val parsed = message().toDomain()
        assertNull(parsed?.replyToUsername)
        assertTrue(parsed?.badges.orEmpty().isEmpty())
    }

    @Test
    fun pinnedMessageIsParsedFromWrappedAndBareShapes() {
        val wrapped = Json.parseToJsonElement(
            """{"message":{"id":"7","content":"Rules: be nice","type":"message",
                "created_at":"2026-12-01T22:00:00Z",
                "sender":{"username":"streamer","identity":{"color":"#FF0000","badges":[{"type":"broadcaster"}]}}},
               "duration":"600"}""",
        )
        val a = parsePinnedMessage(wrapped)
        assertEquals("7", a?.id)
        assertEquals("streamer", a?.username)
        assertEquals("Rules: be nice", a?.content)
        assertEquals(listOf("broadcaster"), a?.badges)

        val bare = Json.parseToJsonElement(
            """{"id":"8","content":"hi","sender":{"username":"mod"}}""",
        )
        assertEquals("8", parsePinnedMessage(bare)?.id)
    }

    @Test
    fun pinnedMessageNullOrMalformedIsIgnored() {
        assertNull(parsePinnedMessage(null))
        assertNull(parsePinnedMessage(JsonNull))
        assertNull(parsePinnedMessage(Json.parseToJsonElement("""{"message":{"content":""}}""")))
        assertNull(parsePinnedMessage(Json.parseToJsonElement("""[1,2]""")))
    }

    @Test
    fun pinnedMessageFieldIsReadFromTheMessagesResponse() {
        val json = """{"data":{"messages":[],"cursor":null,
            "pinned_message":{"message":{"id":"7","content":"pin me","sender":{"username":"s"}}}}}"""
        val data = kickJson.decodeFromString(ChatMessagesResponse.serializer(), json).data
        assertEquals("pin me", parsePinnedMessage(data.pinnedMessage)?.content)
        val none = kickJson.decodeFromString(
            ChatMessagesResponse.serializer(),
            """{"data":{"messages":[],"pinned_message":null}}""",
        ).data
        assertNull(parsePinnedMessage(none.pinnedMessage))
    }

    @Test
    fun tokenizeFindsLinksAndMentions() {
        val segments = tokenizeChatContent("hi @alice see www.example.com now", emptyMap())
        assertTrue(segments.contains(ChatSegment.Mention("@alice")))
        assertTrue(
            segments.contains(ChatSegment.Link("www.example.com", "https://www.example.com")),
        )
        assertTrue(segments.contains(ChatSegment.Text("hi")))
        // A lone "@" is plain text, not a mention.
        assertTrue(tokenizeChatContent("@", emptyMap()).contains(ChatSegment.Text("@")))
    }

    @Test
    fun nativeEmoteUrlUsesKickCdn() {
        assertEquals("https://files.kick.com/emotes/37229/fullsize", kickEmoteUrl("37229"))
    }

    @Test
    fun emojiOnlyDetection() {
        assertTrue(isEmojiOnly("😂"))
        assertTrue(isEmojiOnly("😂 🔥 👍🏽"))
        assertTrue(isEmojiOnly("❤️"))
        assertTrue(!isEmojiOnly("lol 😂"))
        assertTrue(!isEmojiOnly("hello"))
        assertTrue(!isEmojiOnly("   "))
    }

    @Test
    fun jumboOnlyForEmoteAndEmojiOnlyMessages() {
        val emotes = mapOf("KEKW" to "u")
        assertTrue(isJumboChat(tokenizeChatContent("KEKW KEKW", emotes)))
        assertTrue(isJumboChat(tokenizeChatContent("🔥🔥", emotes)))
        assertTrue(isJumboChat(tokenizeChatContent("[emote:1:POG]", emotes)))
        assertTrue(!isJumboChat(tokenizeChatContent("so KEKW", emotes)))
        assertTrue(!isJumboChat(tokenizeChatContent("plain text", emotes)))
    }

    @Test
    fun badgeEmojisAreOrderedAndLimited() {
        assertEquals("🛡️⭐", chatBadgeEmojis(listOf("subscriber", "moderator")))
        assertEquals("", chatBadgeEmojis(listOf("unknown_badge")))
        assertEquals("🎥🛡️💎", chatBadgeEmojis(listOf("broadcaster", "moderator", "vip", "og")))
    }
}
