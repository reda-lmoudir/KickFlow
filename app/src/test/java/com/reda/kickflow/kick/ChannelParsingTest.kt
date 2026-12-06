package com.reda.kickflow.kick

import com.reda.kickflow.kick.models.ChannelResponse
import com.reda.kickflow.kick.models.toDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelParsingTest {

    private val liveJson = """
        {
          "id": 17066209,
          "slug": "rustyloot",
          "followers_count": 11833,
          "verified": false,
          "banner_image": {"url": "https://files.kick.com/images/channel/17066209/banner_image/abc"},
          "user": {
            "username": "rustyloot",
            "bio": "Degen central.",
            "profile_pic": "https://files.kick.com/images/user/17066209/profile_image/xyz.webp"
          },
          "livestream": {
            "id": 142120862,
            "is_live": true,
            "session_title": "Saturday Degen Sesh",
            "viewer_count": 24412,
            "start_time": "2026-12-05 16:55:28",
            "categories": [{"name": "Rust", "slug": "rust"}]
          },
          "playback_url": "https://fa723fc1b171.us-west-2.playback.live-video.net/api/video/v1/channel.m3u8"
        }
    """.trimIndent()

    private val offlineJson = """
        {
          "id": 668,
          "slug": "xqc",
          "followers_count": 1928495,
          "verified": true,
          "banner_image": null,
          "user": {
            "username": "xQc",
            "bio": null,
            "profile_pic": "https://files.kick.com/images/user/676/profile_image/abc.webp"
          },
          "livestream": null
        }
    """.trimIndent()

    @Test
    fun decodesLiveChannel() {
        val channel = kickJson.decodeFromString<ChannelResponse>(liveJson).toDomain()
        assertEquals(17066209L, channel.id)
        assertEquals("rustyloot", channel.slug)
        assertEquals("rustyloot", channel.username)
        assertEquals("Degen central.", channel.bio)
        assertEquals(11833L, channel.followerCount)
        assertEquals(false, channel.verified)
        // playback_url is top-level on the channel response, not inside livestream.
        assertEquals(
            "https://fa723fc1b171.us-west-2.playback.live-video.net/api/video/v1/channel.m3u8",
            channel.playbackUrl,
        )
        assertEquals(
            "https://files.kick.com/images/channel/17066209/banner_image/abc",
            channel.bannerUrl,
        )

        val live = channel.live
        assertEquals("Saturday Degen Sesh", live?.title)
        assertEquals(24412L, live?.viewerCount)
        assertEquals("Rust", live?.categoryName)
        // v2 start_time is "yyyy-MM-dd HH:mm:ss" (UTC), not ISO-8601.
        assertEquals(1796489728000L, live?.startedAtEpochMs)
        // The livestream object carries no thumbnail; the live frame is the
        // channel's live-thumbnail URL.
        assertEquals(
            "https://web.kick.com/api/v1/channels/17066209/thumbnail.jpeg",
            live?.thumbnailUrl,
        )
    }

    @Test
    fun decodesOfflineChannel() {
        val channel = kickJson.decodeFromString<ChannelResponse>(offlineJson).toDomain()
        assertEquals("xQc", channel.username)
        assertEquals(1928495L, channel.followerCount)
        assertEquals(true, channel.verified)
        assertNull(channel.bio)
        assertNull(channel.bannerUrl)
        assertNull(channel.live)
        assertNull(channel.playbackUrl)
    }
}
