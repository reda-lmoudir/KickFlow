package com.reda.kickflow.kick.models

import com.reda.kickflow.kick.KickEndpoints
import com.reda.kickflow.kick.parseKickTimestamp
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChannelResponse(
    val id: Long,
    @SerialName("user_id")
    val userId: Long = 0,
    val slug: String,
    @SerialName("followers_count")
    val followersCount: Long = 0,
    val verified: Boolean = false,
    @SerialName("banner_image")
    val bannerImage: BannerImageDto? = null,
    val user: ChannelUserDto,
    val livestream: ChannelLivestreamDto? = null,
    // Top-level on the channel response (not inside livestream). Real IVS
    // m3u8 while the channel is live; absent/blank when offline.
    @SerialName("playback_url")
    val playbackUrl: String? = null,
)

@Serializable
data class BannerImageDto(
    val url: String? = null,
)

@Serializable
data class ChannelUserDto(
    val username: String,
    val bio: String? = null,
    @SerialName("profile_pic")
    val profilePic: String? = null,
)

@Serializable
data class ChannelLivestreamDto(
    @SerialName("is_live")
    val isLive: Boolean = false,
    @SerialName("session_title")
    val sessionTitle: String? = null,
    @SerialName("viewer_count")
    val viewerCount: Long = 0,
    val categories: List<ChannelCategoryDto> = emptyList(),
    @SerialName("start_time")
    val startTime: String? = null,
)

@Serializable
data class ChannelCategoryDto(
    val name: String = "",
    val slug: String = "",
)

data class ChannelLiveInfo(
    val title: String,
    val viewerCount: Long,
    val categoryName: String?,
    val startedAtEpochMs: Long?,
    val thumbnailUrl: String?,
)

data class Channel(
    val id: Long,
    val userId: Long = 0,
    val slug: String,
    val username: String,
    val bio: String?,
    val avatarUrl: String?,
    val bannerUrl: String?,
    val followerCount: Long,
    val verified: Boolean,
    val live: ChannelLiveInfo?,
    val playbackUrl: String?,
)

fun ChannelResponse.toDomain(): Channel = Channel(
    id = id,
    userId = userId,
    slug = slug,
    username = user.username,
    bio = user.bio?.takeIf { it.isNotBlank() },
    avatarUrl = user.profilePic,
    bannerUrl = bannerImage?.url,
    followerCount = followersCount,
    verified = verified,
    live = livestream?.takeIf { it.isLive }?.let {
        ChannelLiveInfo(
            title = it.sessionTitle.orEmpty(),
            viewerCount = it.viewerCount,
            categoryName = it.categories.firstOrNull()?.name,
            startedAtEpochMs = parseKickTimestamp(it.startTime),
            // The livestream object carries no thumbnail (null); this is the
            // channel's live frame, the same URL Kick returns as the live
            // item's thumbnail in the videos lists.
            thumbnailUrl = KickEndpoints.channelLiveThumbnail(id),
        )
    },
    playbackUrl = playbackUrl?.takeIf { it.isNotBlank() },
)

