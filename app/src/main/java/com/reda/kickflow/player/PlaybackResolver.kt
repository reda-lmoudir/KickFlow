package com.reda.kickflow.player

import com.reda.kickflow.kick.models.Channel
import com.reda.kickflow.kick.models.ChannelClip
import com.reda.kickflow.kick.models.ChannelVideo

// Pure mapping: a channel only yields a playable live stream when it is live
// and Kick returned a playback URL for it.
object PlaybackResolver {

    fun resolve(channel: Channel): Result<ResolvedPlayback> {
        val live = channel.live
            ?: return Result.failure(IllegalStateException("Channel is offline"))
        val url = channel.playbackUrl?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("No playback URL for live stream"))
        return Result.success(
            ResolvedPlayback(
                item = PlayerItem(
                    slug = channel.slug,
                    title = live.title,
                    streamerName = channel.username,
                    thumbnailUrl = live.thumbnailUrl,
                    kind = PlaybackKind.LIVE,
                    viewerCount = live.viewerCount,
                    streamerAvatarUrl = channel.avatarUrl,
                    channelId = channel.id,
                    userId = channel.userId,
                    channelSlug = channel.slug,
                    categoryName = live.categoryName,
                    startedAtEpochMs = live.startedAtEpochMs,
                    followerCount = channel.followerCount,
                    verified = channel.verified,
                ),
                playbackUrl = url,
            ),
        )
    }

    // A VOD plays from the web endpoint's recording_url, matched to the v2
    // video by start_time (the v2 id means nothing to the web endpoint).
    fun resolveVod(
        channel: Channel,
        video: ChannelVideo,
        recordingUrl: String?,
        startEpochMs: Long?,
        startTime: String?,
    ): Result<ResolvedPlayback> {
        val url = recordingUrl?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("No playback URL for this video"))
        return Result.success(
            ResolvedPlayback(
                item = PlayerItem(
                    slug = "vod:${channel.slug}:${video.id}",
                    title = video.title,
                    streamerName = channel.username,
                    thumbnailUrl = video.thumbnailUrl,
                    kind = PlaybackKind.VOD,
                    durationMs = video.durationMs,
                    streamerAvatarUrl = channel.avatarUrl,
                    channelId = channel.id,
                    userId = channel.userId,
                    replayAnchorEpochMs = startEpochMs ?: video.createdAtEpochMs,
                    channelSlug = channel.slug,
                    videoId = video.id,
                    startTime = startTime,
                    followerCount = channel.followerCount,
                    verified = channel.verified,
                    viewCount = video.viewCount,
                ),
                playbackUrl = url,
            ),
        )
    }

    fun resolveClip(clip: ChannelClip): Result<ResolvedPlayback> {
        val url = clip.videoUrl?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("No playback URL for this clip"))
        return Result.success(
            ResolvedPlayback(
                item = PlayerItem(
                    slug = "clip:${clip.id}",
                    title = clip.title,
                    streamerName = clip.channelUsername.orEmpty(),
                    thumbnailUrl = clip.thumbnailUrl,
                    kind = PlaybackKind.CLIP,
                    durationMs = clip.durationSec * 1_000,
                    channelId = clip.channelId,
                    replayAnchorEpochMs = clip.createdAtEpochMs,
                    channelSlug = clip.channelSlug,
                    clipId = clip.id,
                ),
                playbackUrl = url,
            ),
        )
    }
}
