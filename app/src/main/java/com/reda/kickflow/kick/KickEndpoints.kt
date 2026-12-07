package com.reda.kickflow.kick

import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import io.ktor.http.path

object KickEndpoints {
    const val MOBILE_HOST = "mobile.kick.com"
    const val WEB_HOST = "kick.com"
    const val WEB_KICK_HOST = "web.kick.com"

    fun livestreams(
        limit: Int = 24,
        language: String = "en",
        categoryId: Long? = null,
        cursor: String? = null,
    ): String = URLBuilder(URLProtocol.HTTPS, MOBILE_HOST).apply {
        path("api", "v1", "livestreams")
        parameters.append("sort", "viewer_count_desc")
        parameters.append("limit", limit.toString())
        parameters.append("language", language)
        if (categoryId != null) parameters.append("category_id", categoryId.toString())
        if (cursor != null) parameters.append("cursor", cursor)
    }.buildString()

    fun subcategories(page: Int = 1): String = URLBuilder(URLProtocol.HTTPS, WEB_HOST).apply {
        path("api", "v1", "subcategories")
        parameters.append("page", page.toString())
    }.buildString()

    fun channel(slug: String): String = URLBuilder(URLProtocol.HTTPS, WEB_HOST).apply {
        path("api", "v2", "channels", slug)
    }.buildString()

    // Kick's own website search; undocumented, returns up to ~20 channels.
    fun searchChannels(query: String): String = URLBuilder(URLProtocol.HTTPS, WEB_HOST).apply {
        path("api", "search")
        parameters.append("searched_word", query)
    }.buildString()

    fun channelVideos(slug: String): String = URLBuilder(URLProtocol.HTTPS, WEB_HOST).apply {
        path("api", "v2", "channels", slug, "videos")
    }.buildString()

    fun channelClips(slug: String): String = URLBuilder(URLProtocol.HTTPS, WEB_HOST).apply {
        path("api", "v2", "channels", slug, "clips")
    }.buildString()

    // The web videos list carries per-video thumbnails (the v2 list only has the
    // channel thumbnail for every video). Matched to v2 items by start_time.
    fun channelWebVideos(channelId: Long): String = URLBuilder(URLProtocol.HTTPS, WEB_KICK_HOST).apply {
        path("api", "v1", "channels", channelId.toString(), "videos")
    }.buildString()

    // Single web video: the response wraps the video in {"data": {...}} and
    // carries recording_url (the VOD's HLS master playlist).
    fun webVideo(channelId: Long, webVideoId: String): String =
        URLBuilder(URLProtocol.HTTPS, WEB_KICK_HOST).apply {
            path("api", "v1", "channels", channelId.toString(), "videos", webVideoId)
        }.buildString()

    fun clip(clipId: String): String = URLBuilder(URLProtocol.HTTPS, WEB_HOST).apply {
        path("api", "v2", "clips", clipId)
    }.buildString()

    // Chat history / replay: without start_time it returns recent messages;
    // with start_time (ISO-8601) it returns the ~5s window starting there.
    // A cursor pages to older messages (25 per page).
    fun chatMessages(
        channelId: Long,
        startTime: String? = null,
        cursor: String? = null,
    ): String =
        URLBuilder(URLProtocol.HTTPS, WEB_HOST).apply {
            path("api", "v2", "channels", channelId.toString(), "messages")
            if (startTime != null) parameters.append("start_time", startTime)
            if (cursor != null) parameters.append("cursor", cursor)
        }.buildString()

    // The channels the signed-in account follows. Needs the viewer's session
    // token as a bearer; the cursor pages to the next batch.
    fun followedChannels(cursor: Long? = null): String = URLBuilder(URLProtocol.HTTPS, WEB_HOST).apply {
        path("api", "v2", "channels", "followed")
        if (cursor != null) parameters.append("cursor", cursor.toString())
    }.buildString()

    // The signed-in account itself (used only to show its username).
    fun currentUser(): String = URLBuilder(URLProtocol.HTTPS, WEB_HOST).apply {
        path("api", "v1", "user")
    }.buildString()

    // 7TV emotes: global set plus a channel's set (looked up by Kick user id).
    fun sevenTvGlobalEmotes(): String =
        URLBuilder(URLProtocol.HTTPS, "7tv.io").apply {
            path("v3", "emote-sets", "global")
        }.buildString()

    fun sevenTvUser(userId: Long): String = URLBuilder(URLProtocol.HTTPS, "7tv.io").apply {
        path("v3", "users", "kick", userId.toString())
    }.buildString()

    // Current live frame for a channel (same URL Kick itself returns as the live
    // item's thumbnail in the videos lists).
    fun channelLiveThumbnail(channelId: Long): String =
        "https://$WEB_KICK_HOST/api/v1/channels/$channelId/thumbnail.jpeg"
}
