package com.reda.kickflow.kick.models

import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LivestreamsResponse(
    val data: LivestreamsPage,
)

@Serializable
data class LivestreamsPage(
    val livestreams: List<LivestreamDto> = emptyList(),
    val pagination: PaginationDto = PaginationDto(),
)

@Serializable
data class PaginationDto(
    @SerialName("next_cursor")
    val nextCursor: String? = null,
)

@Serializable
data class LivestreamDto(
    val id: String,
    val title: String,
    @SerialName("translated_title")
    val translatedTitle: String? = null,
    @SerialName("viewer_count")
    val viewerCount: Long = 0,
    @SerialName("show_view_count")
    val showViewCount: Boolean = true,
    val thumbnail: ThumbnailDto,
    @SerialName("start_time")
    val startTime: String = "",
    val channel: ChannelRefDto,
    val category: CategoryRefDto,
    val language: String = "en",
    @SerialName("is_mature")
    val isMature: Boolean = false,
)

@Serializable
data class ThumbnailDto(
    val src: String,
    val srcset: String? = null,
)

@Serializable
data class ChannelRefDto(
    val id: Long,
    val slug: String,
    @SerialName("profile_pic")
    val profilePic: String = "",
    val username: String,
)

@Serializable
data class CategoryRefDto(
    val id: Long,
    val name: String,
    val slug: String,
)

data class Livestream(
    val id: String,
    val title: String,
    val streamerName: String,
    val streamerSlug: String,
    val streamerAvatarUrl: String,
    val thumbnailUrl: String,
    val viewerCount: Long,
    val showViewerCount: Boolean,
    val categoryName: String,
    val categorySlug: String,
    val startedAtEpochMs: Long?,
    val language: String,
    val isMature: Boolean,
)

fun LivestreamDto.toDomain(): Livestream = Livestream(
    id = id,
    title = title,
    streamerName = channel.username,
    streamerSlug = channel.slug,
    streamerAvatarUrl = channel.profilePic,
    thumbnailUrl = thumbnail.src,
    viewerCount = viewerCount,
    showViewerCount = showViewCount,
    categoryName = category.name,
    categorySlug = category.slug,
    startedAtEpochMs = runCatching { Instant.parse(startTime).toEpochMilli() }.getOrNull(),
    language = language,
    isMature = isMature,
)
