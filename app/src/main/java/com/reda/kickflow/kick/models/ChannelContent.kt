package com.reda.kickflow.kick.models

import com.reda.kickflow.kick.parseKickTimestamp
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChannelVideoDto(
    val id: Long,
    @SerialName("session_title")
    val sessionTitle: String? = null,
    @SerialName("is_live")
    val isLive: Boolean = false,
    // Milliseconds; 0 for the currently live stream.
    val duration: Long = 0,
    val views: Long = 0,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("start_time")
    val startTime: String? = null,
    val thumbnail: ChannelVideoThumbnailDto? = null,
)

@Serializable
data class ChannelVideoThumbnailDto(
    val src: String? = null,
)

data class ChannelVideo(
    val id: Long,
    val title: String,
    val thumbnailUrl: String?,
    val durationMs: Long,
    val viewCount: Long,
    val createdAtEpochMs: Long?,
    val isLive: Boolean,
    // Raw v2 start_time ("yyyy-MM-dd HH:mm:ss"): needed to find this video
    // in the web list for playback.
    val startTime: String?,
)

fun ChannelVideoDto.toDomain(): ChannelVideo = ChannelVideo(
    id = id,
    title = sessionTitle.orEmpty(),
    thumbnailUrl = thumbnail?.src,
    durationMs = duration,
    viewCount = views,
    createdAtEpochMs = parseKickTimestamp(createdAt),
    isLive = isLive,
    startTime = startTime,
)

// The web videos list is the only source of per-video thumbnails: its
// thumbnail.src is a distinct still per video, while the v2 list repeats the
// channel thumbnail for every item. Match by start instant; a web thumbnail
// that is itself the channel thumbnail (the live item) is ignored.
@Serializable
data class WebVideoListResponse(
    val data: List<WebVideoDto> = emptyList(),
)

@Serializable
data class WebVideoDto(
    val id: String,
    @SerialName("start_time")
    val startTime: String? = null,
    val thumbnail: ChannelVideoThumbnailDto? = null,
)

internal fun List<ChannelVideoDto>.withWebThumbnails(webVideos: List<WebVideoDto>): List<ChannelVideo> {
    val thumbsByStart = webVideos.mapNotNull { web ->
        val src = web.thumbnail?.src
        if (src == null || "/videos/" !in src) return@mapNotNull null
        parseKickTimestamp(web.startTime)?.let { it to src }
    }.toMap()
    return map { dto ->
        val video = dto.toDomain()
        val webThumb = parseKickTimestamp(dto.startTime)?.let { thumbsByStart[it] }
        if (webThumb != null) video.copy(thumbnailUrl = webThumb) else video
    }
}

// The web list is also how a VOD's playback URL is found: match by start
// instant, then fetch that web video's recording_url. The v2 id cannot be
// passed to the web endpoint (different id system).
fun List<WebVideoDto>.findByStart(startEpochMs: Long?): WebVideoDto? {
    if (startEpochMs == null) return null
    return firstOrNull { parseKickTimestamp(it.startTime) == startEpochMs }
}

// Single web video response: {"data": {...}, "message": "Success"}.
@Serializable
data class WebVideoDetailResponse(
    val data: WebVideoDetailDto = WebVideoDetailDto(),
)

@Serializable
data class WebVideoDetailDto(
    val id: String = "",
    val title: String? = null,
    @SerialName("recording_url")
    val recordingUrl: String? = null,
    // Seconds.
    val duration: Long = 0,
    @SerialName("start_time")
    val startTime: String? = null,
    val thumbnail: ChannelVideoThumbnailDto? = null,
)

@Serializable
data class ChannelClipsResponse(
    val clips: List<ChannelClipDto> = emptyList(),
    @SerialName("nextCursor")
    val nextCursor: String? = null,
)

@Serializable
data class ChannelClipDto(
    val id: String,
    val title: String? = null,
    @SerialName("thumbnail_url")
    val thumbnailUrl: String? = null,
    // Seconds.
    val duration: Long = 0,
    @SerialName("view_count")
    val viewCount: Long = 0,
    @SerialName("created_at")
    val createdAt: String? = null,
    // HLS master playlist; present in both the list and the single fetch.
    @SerialName("video_url")
    val videoUrl: String? = null,
    // Only present on the single-clip fetch; the list carries no channel object.
    val channel: ClipChannelDto? = null,
)

@Serializable
data class ClipChannelDto(
    val id: Long = 0,
    val username: String? = null,
    val slug: String? = null,
)

@Serializable
data class ClipResponse(
    val clip: ChannelClipDto = ChannelClipDto(id = ""),
)

data class ChannelClip(
    val id: String,
    val title: String,
    val thumbnailUrl: String?,
    val durationSec: Long,
    val viewCount: Long,
    val createdAtEpochMs: Long?,
    val videoUrl: String?,
    val channelId: Long,
    val channelSlug: String?,
    val channelUsername: String?,
)

fun ChannelClipDto.toDomain(): ChannelClip = ChannelClip(
    id = id,
    title = title.orEmpty(),
    thumbnailUrl = thumbnailUrl,
    durationSec = duration,
    viewCount = viewCount,
    createdAtEpochMs = parseKickTimestamp(createdAt),
    videoUrl = videoUrl?.takeIf { it.isNotBlank() },
    channelId = channel?.id ?: 0,
    channelSlug = channel?.slug,
    channelUsername = channel?.username,
)
