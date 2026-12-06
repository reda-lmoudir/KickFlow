package com.reda.kickflow.kick

import com.reda.kickflow.kick.models.LivestreamsResponse
import com.reda.kickflow.kick.models.toDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LivestreamParsingTest {

    private val sampleJson = """
        {
          "data": {
            "livestreams": [
              {
                "id": "01a245d3-9968-7d14-a246-dea821c0bbc8",
                "title": "wesley agora fala!!!!",
                "translated_title": "wesley is speaking now!!!!",
                "viewer_count": 10029,
                "show_view_count": false,
                "thumbnail": {
                  "src": "https://web.kick.com/api/v1/channels/143720879/thumbnail.jpeg?height=720",
                  "srcset": "https://web.kick.com/api/v1/channels/143720879/thumbnail.jpeg?height=1080 1920w"
                },
                "start_time": "2026-12-05T10:50:25Z",
                "channel": {
                  "id": 143720879,
                  "slug": "gbacesso",
                  "profile_pic": "https://kick.com/img/default-profile-pictures/default-avatar-2.webp",
                  "username": "gbacesso"
                },
                "category": {"id": 15, "name": "Just Chatting", "slug": "just-chatting"},
                "language": "en",
                "caption_language_codes": [],
                "is_mature": false,
                "tags": []
              },
              {
                "id": "01a2401c-1158-70bd-aaa3-0ed1c2f1f9ad",
                "title": "24/7 stream",
                "viewer_count": 2,
                "show_view_count": true,
                "thumbnail": {"src": "https://web.kick.com/api/v1/channels/1/thumbnail.jpeg?height=720"},
                "start_time": "2026-12-04T08:11:51Z",
                "channel": {"id": 1, "slug": "abodby", "username": "abodby"},
                "category": {"id": 157, "name": "Garena Free Fire", "slug": "Garena-Free-Fire"},
                "language": "ar",
                "is_mature": false
              }
            ],
            "pagination": {"next_cursor": "eyJvIjoyNH0"}
          },
          "message": ""
        }
    """.trimIndent()

    @Test
    fun decodesLivestreamsPage() {
        val response = kickJson.decodeFromString<LivestreamsResponse>(sampleJson)
        val streams = response.data.livestreams
        assertEquals(2, streams.size)
        assertEquals("eyJvIjoyNH0", response.data.pagination.nextCursor)

        val first = streams[0]
        assertEquals("01a245d3-9968-7d14-a246-dea821c0bbc8", first.id)
        assertEquals("wesley agora fala!!!!", first.title)
        assertEquals(10029L, first.viewerCount)
        assertEquals(false, first.showViewCount)
        assertEquals("gbacesso", first.channel.username)
        assertEquals("Just Chatting", first.category.name)

        val second = streams[1]
        assertEquals("abodby", second.channel.username)
        assertEquals(null, second.translatedTitle)
        assertNull(second.thumbnail.srcset)
    }

    @Test
    fun toDomainMapsFields() {
        val response = kickJson.decodeFromString<LivestreamsResponse>(sampleJson)
        val domain = response.data.livestreams[0].toDomain()
        assertEquals("wesley agora fala!!!!", domain.title)
        assertEquals("gbacesso", domain.streamerName)
        assertEquals("Just Chatting", domain.categoryName)
        assertEquals(10029L, domain.viewerCount)
        assertEquals(false, domain.showViewerCount)
        assertEquals(1796467825000L, domain.startedAtEpochMs)
    }
}
