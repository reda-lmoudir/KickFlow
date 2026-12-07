package com.reda.kickflow.player

import com.reda.kickflow.kick.models.Channel
import com.reda.kickflow.kick.models.ChannelLiveInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResolverTest {

    private fun channel(live: ChannelLiveInfo?, playbackUrl: String?) = Channel(
        id = 17066209L,
        slug = "rustyloot",
        username = "rustyloot",
        bio = null,
        avatarUrl = null,
        bannerUrl = null,
        followerCount = 11833L,
        verified = false,
        live = live,
        playbackUrl = playbackUrl,
    )

    private val liveInfo = ChannelLiveInfo(
        title = "Saturday Degen Sesh",
        viewerCount = 24412L,
        categoryName = "Rust",
        startedAtEpochMs = 1796489728000L,
        thumbnailUrl = "https://web.kick.com/api/v1/channels/17066209/thumbnail.jpeg",
    )

    @Test
    fun resolvesLiveChannelWithPlaybackUrl() {
        val result = PlaybackResolver.resolve(
            channel(liveInfo, "https://example.playback.live-video.net/api/video/v1/channel.m3u8"),
        )
        assertTrue(result.isSuccess)
        val playback = result.getOrThrow()
        assertEquals("rustyloot", playback.item.slug)
        assertEquals("Saturday Degen Sesh", playback.item.title)
        assertEquals("rustyloot", playback.item.streamerName)
        assertEquals("Rust", playback.item.categoryName)
        assertEquals(1796489728000L, playback.item.startedAtEpochMs)
        assertEquals(11833L, playback.item.followerCount)
        assertEquals(
            "https://example.playback.live-video.net/api/video/v1/channel.m3u8",
            playback.playbackUrl,
        )
    }

    @Test
    fun offlineChannelFails() {
        val result = PlaybackResolver.resolve(
            channel(null, "https://example.playback.live-video.net/api/video/v1/channel.m3u8"),
        )
        assertTrue(result.isFailure)
    }

    @Test
    fun liveChannelWithoutPlaybackUrlFails() {
        val result = PlaybackResolver.resolve(channel(liveInfo, null))
        assertTrue(result.isFailure)
    }

    @Test
    fun liveChannelWithBlankPlaybackUrlFails() {
        val result = PlaybackResolver.resolve(channel(liveInfo, "   "))
        assertTrue(result.isFailure)
    }
}
