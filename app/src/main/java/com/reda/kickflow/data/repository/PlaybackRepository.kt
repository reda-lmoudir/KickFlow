package com.reda.kickflow.data.repository

import com.reda.kickflow.kick.KickWeb
import com.reda.kickflow.kick.models.findByStart
import com.reda.kickflow.kick.parseKickTimestamp
import com.reda.kickflow.player.PlaybackResolver
import com.reda.kickflow.player.ResolvedPlayback
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackRepository @Inject constructor(
    private val kickWeb: KickWeb,
) {
    suspend fun livePlayback(slug: String): Result<ResolvedPlayback> =
        kickWeb.channel(slug).mapCatching { channel ->
            PlaybackResolver.resolve(channel).getOrThrow()
        }

    // VOD: the v2 id means nothing to the web endpoint, so the video is found
    // in the channel's web list by start_time, then its recording_url is fetched.
    suspend fun vodPlayback(
        channelSlug: String,
        videoId: Long,
        startTime: String,
    ): Result<ResolvedPlayback> = runCatching {
        val channel = kickWeb.channel(channelSlug).getOrThrow()
        val startEpochMs = parseKickTimestamp(startTime)
        val videos = kickWeb.channelVideos(channelSlug, channel.id).getOrThrow()
        val video = videos.firstOrNull { it.id == videoId }
            ?: throw IllegalStateException("Video not found on this channel")
        val webVideos = kickWeb.channelWebVideos(channel.id).getOrThrow()
        val webVideo = webVideos.findByStart(startEpochMs)
            ?: throw IllegalStateException("Video not found on this channel")
        val detail = kickWeb.webVideo(channel.id, webVideo.id).getOrThrow()
        PlaybackResolver.resolveVod(
            channel = channel,
            video = video,
            recordingUrl = detail.recordingUrl,
            startEpochMs = startEpochMs,
            startTime = startTime,
        ).getOrThrow()
    }

    suspend fun clipPlayback(clipId: String): Result<ResolvedPlayback> =
        kickWeb.clip(clipId).mapCatching { clip ->
            PlaybackResolver.resolveClip(clip).getOrThrow()
        }
}
