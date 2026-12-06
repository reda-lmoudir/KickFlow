package com.reda.kickflow.kick

import com.reda.kickflow.kick.models.ChannelClipDto
import com.reda.kickflow.kick.models.ChannelClipsResponse
import com.reda.kickflow.kick.models.ChannelVideoDto
import com.reda.kickflow.kick.models.WebVideoListResponse
import com.reda.kickflow.kick.models.toDomain
import com.reda.kickflow.kick.models.withWebThumbnails
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelContentParsingTest {

    private val videosJson = """
        [
          {
            "id": 141790266,
            "session_title": "WUBATHON DAY  5 - MORNING SHIFT",
            "is_live": true,
            "duration": 0,
            "views": 0,
            "created_at": "2026-12-03 22:24:53",
            "thumbnail": {"src": "https://web.kick.com/api/v1/channels/55899510/thumbnail.jpeg?height=720"}
          },
          {
            "id": 141421092,
            "session_title": "WUBATHON DAY  3 - CHILLIN",
            "is_live": false,
            "duration": 172797000,
            "views": 70396,
            "created_at": "2026-12-01 22:24:42",
            "thumbnail": {"src": "https://web.kick.com/api/v1/channels/55899510/thumbnail.jpeg?height=720"}
          }
        ]
    """.trimIndent()

    private val clipsJson = """
        {
          "clips": [
            {
              "id": "clip_01M93PJ16TBKCNBVXD85B4V407",
              "title": "end N1 ceremony",
              "thumbnail_url": "https://clips.kick.com/clips/73/clip_01M93PJ16TBKCNBVXD85B4V407/thumbnail.webp",
              "duration": 142,
              "view_count": 0,
              "created_at": "2026-12-05T18:13:36.111489Z"
            }
          ],
          "nextCursor": "abc"
        }
    """.trimIndent()

    @Test
    fun decodesVideosAndFlagsLiveItem() {
        val videos = kickJson.decodeFromString<List<ChannelVideoDto>>(videosJson).map { it.toDomain() }
        assertEquals(2, videos.size)
        val live = videos[0]
        assertTrue(live.isLive)
        assertEquals(0L, live.durationMs)
        val past = videos[1]
        assertFalse(past.isLive)
        assertEquals(141421092L, past.id)
        assertEquals("WUBATHON DAY  3 - CHILLIN", past.title)
        assertEquals(172797000L, past.durationMs)
        assertEquals(70396L, past.viewCount)
        assertEquals(
            Instant.parse("2026-12-01T22:24:42Z").toEpochMilli(),
            past.createdAtEpochMs,
        )
        assertEquals(
            "https://web.kick.com/api/v1/channels/55899510/thumbnail.jpeg?height=720",
            past.thumbnailUrl,
        )
    }

    @Test
    fun videoWithoutThumbnailMapsToNull() {
        val dto = kickJson.decodeFromString<ChannelVideoDto>(
            """{"id": 1, "session_title": "x", "is_live": false, "duration": 1000, "views": 5}""",
        )
        assertNull(dto.toDomain().thumbnailUrl)
    }

    // Real paymoneywubby values: the v2 item's start_time matches the web
    // item's ISO start_time, so the web per-video still replaces the channel
    // thumbnail.
    private val webVideosJson = """
        {
          "data": [
            {
              "id": "01a2241b-cf20-7394-8372-3c1bd9ece0dc",
              "start_time": "2026-12-01T22:24:39Z",
              "thumbnail": {"src": "https://web.kick.com/api/v1/videos/01a2241b-cf20-7394-8372-3c1bd9ece0dc/thumbnails/16789000.jpeg?cwt=abc"}
            },
            {
              "id": "01a23e02-a738-7000-8e15-b9e9454f746a",
              "start_time": "2026-12-03T22:24:51Z",
              "thumbnail": {"src": "https://web.kick.com/api/v1/channels/55899510/thumbnail.jpeg"}
            }
          ]
        }
    """.trimIndent()

    @Test
    fun webThumbnailsReplaceChannelThumbnail() {
        val v2 = kickJson.decodeFromString<List<ChannelVideoDto>>(
            """
            [{
              "id": 141421092,
              "session_title": "WUBATHON DAY  3 - CHILLIN",
              "is_live": false,
              "duration": 172797000,
              "views": 70396,
              "created_at": "2026-12-01 22:24:42",
              "start_time": "2026-12-01 22:24:39",
              "thumbnail": {"src": "https://web.kick.com/api/v1/channels/55899510/thumbnail.jpeg?height=720"}
            }]
            """.trimIndent(),
        )
        val web = kickJson.decodeFromString<WebVideoListResponse>(webVideosJson)
        val merged = v2.withWebThumbnails(web.data)
        assertEquals(1, merged.size)
        assertEquals(
            "https://web.kick.com/api/v1/videos/01a2241b-cf20-7394-8372-3c1bd9ece0dc/thumbnails/16789000.jpeg?cwt=abc",
            merged[0].thumbnailUrl,
        )
    }

    @Test
    fun webThumbnailWithoutStartTimeMatchKeepsV2Thumbnail() {
        val v2 = kickJson.decodeFromString<List<ChannelVideoDto>>(
            """
            [{
              "id": 141421092,
              "session_title": "WUBATHON DAY  3 - CHILLIN",
              "is_live": false,
              "duration": 172797000,
              "views": 70396,
              "created_at": "2026-12-01 22:24:42",
              "start_time": "2026-11-30 00:09:12",
              "thumbnail": {"src": "https://web.kick.com/api/v1/channels/55899510/thumbnail.jpeg?height=720"}
            }]
            """.trimIndent(),
        )
        val web = kickJson.decodeFromString<WebVideoListResponse>(webVideosJson)
        val merged = v2.withWebThumbnails(web.data)
        assertEquals(
            "https://web.kick.com/api/v1/channels/55899510/thumbnail.jpeg?height=720",
            merged[0].thumbnailUrl,
        )
    }

    @Test
    fun channelThumbnailInWebListIsIgnored() {
        val v2 = kickJson.decodeFromString<List<ChannelVideoDto>>(
            """
            [{
              "id": 141790266,
              "session_title": "WUBATHON DAY  5 - MORNING SHIFT",
              "is_live": false,
              "duration": 172796000,
              "views": 127194,
              "created_at": "2026-12-03 22:24:53",
              "start_time": "2026-12-03 22:24:51",
              "thumbnail": {"src": "https://web.kick.com/api/v1/channels/55899510/thumbnail.jpeg?height=720"}
            }]
            """.trimIndent(),
        )
        val web = kickJson.decodeFromString<WebVideoListResponse>(webVideosJson)
        val merged = v2.withWebThumbnails(web.data)
        assertEquals(
            "https://web.kick.com/api/v1/channels/55899510/thumbnail.jpeg?height=720",
            merged[0].thumbnailUrl,
        )
    }

    @Test
    fun decodesClips() {
        val response = kickJson.decodeFromString<ChannelClipsResponse>(clipsJson)
        assertEquals("abc", response.nextCursor)
        val clips = response.clips.map { it.toDomain() }
        assertEquals(1, clips.size)
        val clip = clips[0]
        assertEquals("clip_01M93PJ16TBKCNBVXD85B4V407", clip.id)
        assertEquals("end N1 ceremony", clip.title)
        assertEquals(142L, clip.durationSec)
        assertEquals(0L, clip.viewCount)
        assertEquals(
            Instant.parse("2026-12-05T18:13:36.111489Z").toEpochMilli(),
            clip.createdAtEpochMs,
        )
        assertTrue(clip.thumbnailUrl!!.endsWith("thumbnail.webp"))
    }
}
