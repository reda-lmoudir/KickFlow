package com.reda.kickflow.player

import androidx.media3.common.TrackGroup

enum class PlaybackKind {
    LIVE, VOD, CLIP,
}

data class PlayerItem(
    val slug: String,
    val title: String,
    val streamerName: String,
    val thumbnailUrl: String?,
    val kind: PlaybackKind = PlaybackKind.LIVE,
    // VOD/clip total length; 0 for live.
    val durationMs: Long = 0,
    // Live viewer count at load time; 0 when unknown or not live.
    val viewerCount: Long = 0,
    val streamerAvatarUrl: String? = null,
    val channelId: Long = 0,
    // Kick user id, for channel 7TV emotes; 0 when unknown.
    val userId: Long = 0,
    // Replay chat anchor: the VOD's start time, or a clip's created_at.
    // Null for live (chat is polled live instead).
    val replayAnchorEpochMs: Long? = null,
    // Route params, so the mini-player can reopen the right destination.
    val channelSlug: String? = null,
    val videoId: Long? = null,
    val startTime: String? = null,
    val clipId: String? = null,
    // Shown in the info panel under the video.
    val categoryName: String? = null,
    // When the live stream started (null for recordings).
    val startedAtEpochMs: Long? = null,
    val followerCount: Long = 0,
    val verified: Boolean = false,
    // VOD views; 0 when unknown.
    val viewCount: Long = 0,
) {
    val isLive: Boolean get() = kind == PlaybackKind.LIVE
}

data class VideoQuality(
    val label: String,
    val height: Int,
    val isAuto: Boolean,
    val trackGroup: TrackGroup? = null,
    val trackIndex: Int = -1,
    val isAudioOnly: Boolean = false,
) {
    companion object {
        val Auto = VideoQuality(label = "Auto", height = 0, isAuto = true)
        val AudioOnly = VideoQuality(label = "Audio only", height = 0, isAuto = false, isAudioOnly = true)
    }
}

data class ResolvedPlayback(
    val item: PlayerItem,
    val playbackUrl: String,
)
