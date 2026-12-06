package com.reda.kickflow.player

import com.reda.kickflow.kick.models.Channel
import com.reda.kickflow.kick.models.ChannelClip
import com.reda.kickflow.kick.models.ChannelLiveInfo
import com.reda.kickflow.kick.models.ChannelVideo
import com.reda.kickflow.kick.models.WebVideoDto
import com.reda.kickflow.kick.models.findByStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VodClipPlaybackTest {

    private fun channel() = Channel(
        id = 55899510L,
        userId = 57028734L,
        slug = "paymoneywubby",
        username = "PaymoneyWubby",
        bio = null,
        avatarUrl = null,
        bannerUrl = null,
        followerCount = 53800L,
        verified = true,
        live = ChannelLiveInfo(
            title = "WUBATHON DAY 5",
            viewerCount = 9900L,
            categoryName = "Just Chatting",
            startedAtEpochMs = 1796163879000L,
            thumbnailUrl = "https://web.kick.com/api/v1/channels/55899510/thumbnail.jpeg",
        ),
        playbackUrl = "https://example.playback.live-video.net/live.m3u8",
    )

    private fun video() = ChannelVideo(
        id = 141421092L,
        title = "WUBATHON DAY 3",
        thumbnailUrl = "https://web.kick.com/api/v1/videos/x/thumbnails/y.jpeg",
        durationMs = 172797000L,
        viewCount = 70396L,
        createdAtEpochMs = 1796163882000L,
        isLive = false,
        startTime = "2026-12-01 22:24:39",
    )

    private fun clip() = ChannelClip(
        id = "clip_01M93TCJ9PST8AMXGMB11F82X5",
        title = "Mahjong Waitlist: 100 Subs Only",
        thumbnailUrl = "https://files.kick.com/clip-thumb.webp",
        durationSec = 90L,
        viewCount = 0L,
        createdAtEpochMs = 1796163879000L,
        videoUrl = "https://clips.kick.com/clips/af/clip_01M93TCJ9PST8AMXGMB11F82X5/master.m3u8",
        channelId = 55899510L,
        channelSlug = "paymoneywubby",
        channelUsername = "PaymoneyWubby",
    )

    @Test
    fun resolveVodBuildsVodItem() {
        val result = PlaybackResolver.resolveVod(
            channel = channel(),
            video = video(),
            recordingUrl = "https://stream.kick.com/ivs/master.m3u8",
            startEpochMs = 1796163879000L,
            startTime = "2026-12-01 22:24:39",
        )
        assertTrue(result.isSuccess)
        val playback = result.getOrThrow()
        assertEquals("https://stream.kick.com/ivs/master.m3u8", playback.playbackUrl)
        val item = playback.item
        assertEquals(PlaybackKind.VOD, item.kind)
        assertEquals("vod:paymoneywubby:141421092", item.slug)
        assertEquals(172797000L, item.durationMs)
        assertEquals(55899510L, item.channelId)
        assertEquals(1796163879000L, item.replayAnchorEpochMs)
        assertEquals("2026-12-01 22:24:39", item.startTime)
    }

    @Test
    fun resolveVodWithoutRecordingUrlFails() {
        val result = PlaybackResolver.resolveVod(
            channel = channel(),
            video = video(),
            recordingUrl = null,
            startEpochMs = 1796163879000L,
            startTime = "2026-12-01 22:24:39",
        )
        assertTrue(result.isFailure)
    }

    @Test
    fun resolveClipBuildsClipItem() {
        val result = PlaybackResolver.resolveClip(clip())
        assertTrue(result.isSuccess)
        val playback = result.getOrThrow()
        assertEquals(
            "https://clips.kick.com/clips/af/clip_01M93TCJ9PST8AMXGMB11F82X5/master.m3u8",
            playback.playbackUrl,
        )
        val item = playback.item
        assertEquals(PlaybackKind.CLIP, item.kind)
        assertEquals("clip:clip_01M93TCJ9PST8AMXGMB11F82X5", item.slug)
        assertEquals(90_000L, item.durationMs)
        assertEquals(1796163879000L, item.replayAnchorEpochMs)
    }

    @Test
    fun resolveClipWithoutVideoUrlFails() {
        val result = PlaybackResolver.resolveClip(clip().copy(videoUrl = null))
        assertTrue(result.isFailure)
    }

    @Test
    fun findByStartMatchesWebVideoByInstant() {
        val webVideos = listOf(
            WebVideoDto(id = "aaa", startTime = "2026-12-01T20:00:00Z"),
            WebVideoDto(id = "01a233b5-c058-7a6c-8ad1-8d28f7512958", startTime = "2026-12-01T22:24:39Z"),
        )
        // v2 start_time has no T and no zone; the web list is ISO-8601.
        val found = webVideos.findByStart(1796163879000L)
        assertEquals("01a233b5-c058-7a6c-8ad1-8d28f7512958", found?.id)
    }

    @Test
    fun findByStartReturnsNullWithoutMatch() {
        val webVideos = listOf(
            WebVideoDto(id = "aaa", startTime = "2026-12-01T20:00:00Z"),
        )
        assertNull(webVideos.findByStart(1796163879000L))
        assertNull(webVideos.findByStart(null))
    }
}
