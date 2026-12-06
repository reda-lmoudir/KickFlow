package com.reda.kickflow.kick

import org.junit.Assert.assertTrue
import org.junit.Test

class KickEndpointsTest {

    @Test
    fun livestreamsUrlHasRequiredParams() {
        val url = KickEndpoints.livestreams()
        assertTrue(url.startsWith("https://mobile.kick.com/api/v1/livestreams"))
        assertTrue(url.contains("sort=viewer_count_desc"))
        assertTrue(url.contains("limit=24"))
        assertTrue(url.contains("language=en"))
    }

    @Test
    fun livestreamsUrlWithCategoryAndCursor() {
        val url = KickEndpoints.livestreams(limit = 10, categoryId = 15, cursor = "abc123")
        assertTrue(url.contains("category_id=15"))
        assertTrue(url.contains("cursor=abc123"))
        assertTrue(url.contains("limit=10"))
    }

    @Test
    fun livestreamsUrlOmitsOptionalParams() {
        val url = KickEndpoints.livestreams()
        assertTrue(!url.contains("category_id"))
        assertTrue(!url.contains("cursor"))
    }

    @Test
    fun subcategoriesUrl() {
        assertTrue(KickEndpoints.subcategories() == "https://kick.com/api/v1/subcategories?page=1")
        assertTrue(KickEndpoints.subcategories(3) == "https://kick.com/api/v1/subcategories?page=3")
    }

    @Test
    fun channelUrl() {
        assertTrue(KickEndpoints.channel("xqc") == "https://kick.com/api/v2/channels/xqc")
    }

    @Test
    fun channelVideosUrl() {
        assertTrue(
            KickEndpoints.channelVideos("xqc") == "https://kick.com/api/v2/channels/xqc/videos",
        )
    }

    @Test
    fun channelClipsUrl() {
        assertTrue(
            KickEndpoints.channelClips("xqc") == "https://kick.com/api/v2/channels/xqc/clips",
        )
    }

    @Test
    fun channelWebVideosUrl() {
        assertTrue(
            KickEndpoints.channelWebVideos(55899510L) ==
                "https://web.kick.com/api/v1/channels/55899510/videos",
        )
    }

    @Test
    fun channelLiveThumbnailUrl() {
        assertTrue(
            KickEndpoints.channelLiveThumbnail(55899510L) ==
                "https://web.kick.com/api/v1/channels/55899510/thumbnail.jpeg",
        )
    }

    @Test
    fun webVideoUrl() {
        assertTrue(
            KickEndpoints.webVideo(55899510L, "01a233b5-c058-7a6c-8ad1-8d28f7512958") ==
                "https://web.kick.com/api/v1/channels/55899510/videos/01a233b5-c058-7a6c-8ad1-8d28f7512958",
        )
    }

    @Test
    fun clipUrl() {
        assertTrue(
            KickEndpoints.clip("clip_01M93TCJ9PST8AMXGMB11F82X5") ==
                "https://kick.com/api/v2/clips/clip_01M93TCJ9PST8AMXGMB11F82X5",
        )
    }

    @Test
    fun chatMessagesUrlWithoutStartTime() {
        assertTrue(
            KickEndpoints.chatMessages(55899510L) ==
                "https://kick.com/api/v2/channels/55899510/messages",
        )
    }

    @Test
    fun chatMessagesUrlWithStartTime() {
        val url = KickEndpoints.chatMessages(55899510L, "2026-12-01T22:24:39Z")
        assertTrue(url.startsWith("https://kick.com/api/v2/channels/55899510/messages?"))
        assertTrue(url.contains("start_time=2026-12-01T22%3A24%3A39Z") || url.contains("start_time=2026-12-01T22:24:39Z"))
    }

    @Test
    fun chatMessagesUrlWithCursor() {
        val url = KickEndpoints.chatMessages(55899510L, cursor = "1796500522756184")
        assertTrue(url.startsWith("https://kick.com/api/v2/channels/55899510/messages?"))
        assertTrue(url.contains("cursor=1796500522756184"))
    }

    @Test
    fun sevenTvUrls() {
        assertTrue(KickEndpoints.sevenTvGlobalEmotes() == "https://7tv.io/v3/emote-sets/global")
        assertTrue(
            KickEndpoints.sevenTvUser(57028734L) == "https://7tv.io/v3/users/kick/57028734",
        )
    }

    @Test
    fun searchChannelsUrlEncodesQuery() {
        assertTrue(
            KickEndpoints.searchChannels("xqc") == "https://kick.com/api/search?searched_word=xqc",
        )
        val spaced = KickEndpoints.searchChannels("la cobra")
        assertTrue(spaced.startsWith("https://kick.com/api/search?searched_word=la"))
        assertTrue(!spaced.contains(" "))
    }
}
