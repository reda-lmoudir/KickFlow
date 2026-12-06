package com.reda.kickflow.di

import com.reda.kickflow.kick.kickJson
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import javax.inject.Singleton

// Replaces the real network client in Robolectric tests with canned Kick responses,
// so the real app (real ViewModels, real screens, real NavHost) can run offline.
@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [NetworkModule::class],
)
object FakeNetworkModule {

    private fun livestreamsJson(categoryId: String?): String {
        val (title, channel) = if (categoryId == "15") {
            "Just Chatting stream" to "chatstreamer"
        } else {
            "wesley agora fala!!!!" to "gbacesso"
        }
        return """
        {
          "data": {
            "livestreams": [
              {
                "id": "01a245d3-9968-7d14-a246-dea821c0bbc8",
                "title": "$title",
                "viewer_count": 10029,
                "thumbnail": {"src": "https://web.kick.com/thumb.jpeg"},
                "start_time": "2026-12-05T10:50:25Z",
                "channel": {"id": 143720879, "slug": "$channel", "username": "$channel"},
                "category": {"id": 15, "name": "Just Chatting", "slug": "just-chatting"},
                "language": "en",
                "is_mature": false
              }
            ],
            "pagination": {"next_cursor": null}
          },
          "message": ""
        }
        """.trimIndent()
    }

    private val subcategoriesJson = """
        {
          "current_page": 1,
          "data": [
            {"id": 15, "category_id": 2, "name": "Just Chatting", "slug": "just-chatting",
             "viewers": 273736,
             "banner": {"url": "https://files.kick.com/images/subcategories/15/banner.webp"}},
            {"id": 157, "category_id": 3, "name": "Garena Free Fire", "slug": "Garena-Free-Fire",
             "viewers": 1204}
          ],
          "next_page_url": null,
          "per_page": 10,
          "total": 2
        }
    """.trimIndent()

    // Canned channel page for the fake Home stream's channel ("gbacesso"):
    // one past VOD and one clip, plus the web lookups VOD playback needs.
    private val channelJson = """
        {
          "id": 143720879,
          "user_id": 57028734,
          "slug": "gbacesso",
          "followers_count": 1234,
          "verified": false,
          "banner_image": null,
          "user": {
            "username": "gbacesso",
            "bio": null,
            "profile_pic": "https://files.kick.com/images/user/143720879/profile_image/abc.webp"
          },
          "livestream": null
        }
    """.trimIndent()

    private val channelVideosJson = """
        [
          {
            "id": 141421092,
            "session_title": "WUBATHON DAY 3 - CHILLIN",
            "is_live": false,
            "duration": 172797000,
            "views": 70396,
            "created_at": "2026-12-01 22:24:42",
            "start_time": "2026-12-01 22:24:39",
            "thumbnail": {"src": "https://web.kick.com/api/v1/channels/143720879/thumbnail.jpeg?height=720"}
          }
        ]
    """.trimIndent()

    private val channelWebVideosJson = """
        {
          "data": [
            {
              "id": "01a2241b-cf20-7394-8372-3c1bd9ece0dc",
              "start_time": "2026-12-01T22:24:39Z",
              "thumbnail": {"src": "https://web.kick.com/api/v1/videos/01a2241b-cf20-7394-8372-3c1bd9ece0dc/thumbnails/16789000.jpeg?cwt=abc"}
            }
          ]
        }
    """.trimIndent()

    private val webVideoDetailJson = """
        {
          "data": {
            "id": "01a2241b-cf20-7394-8372-3c1bd9ece0dc",
            "title": "WUBATHON DAY 3 - CHILLIN",
            "recording_url": "https://example.invalid/vod-master.m3u8",
            "duration": 172797,
            "start_time": "2026-12-01T22:24:39Z"
          },
          "message": "Success"
        }
    """.trimIndent()

    private val channelClipsJson = """
        {
          "clips": [
            {
              "id": "clip_01M93PJ16TBKCNBVXD85B4V407",
              "title": "end N1 ceremony",
              "thumbnail_url": "https://clips.kick.com/clips/73/clip_01M93PJ16TBKCNBVXD85B4V407/thumbnail.webp",
              "duration": 142,
              "view_count": 0,
              "created_at": "2026-12-05T18:13:36.111489Z",
              "video_url": "https://example.invalid/clip-master.m3u8"
            }
          ],
          "nextCursor": null
        }
    """.trimIndent()

    private val singleClipJson = """
        {
          "clip": {
            "id": "clip_01M93PJ16TBKCNBVXD85B4V407",
            "title": "end N1 ceremony",
            "thumbnail_url": "https://clips.kick.com/clips/73/clip_01M93PJ16TBKCNBVXD85B4V407/thumbnail.webp",
            "duration": 142,
            "view_count": 0,
            "created_at": "2026-12-05T18:13:36.111489Z",
            "video_url": "https://example.invalid/clip-master.m3u8",
            "channel": {"id": 143720879, "username": "gbacesso", "slug": "gbacesso"}
          }
        }
    """.trimIndent()

    private val emptyMessagesJson = """{"data": {"messages": [], "cursor": null}}"""

    @Provides
    @Singleton
    fun provideKickHttpClient(): HttpClient {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.contains("livestreams") -> respond(
                    content = livestreamsJson(request.url.parameters["category_id"]),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                path.contains("subcategories") -> respond(
                    content = subcategoriesJson,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                path == "/api/v2/channels/gbacesso/videos" -> respond(
                    content = channelVideosJson,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                path == "/api/v2/channels/gbacesso/clips" -> respond(
                    content = channelClipsJson,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                path == "/api/v2/channels/gbacesso" -> respond(
                    content = channelJson,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                path.startsWith("/api/v2/clips/") -> respond(
                    content = singleClipJson,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                path == "/api/v1/channels/143720879/videos" -> respond(
                    content = channelWebVideosJson,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                path.startsWith("/api/v1/channels/143720879/videos/") -> respond(
                    content = webVideoDetailJson,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                path.contains("/messages") -> respond(
                    content = emptyMessagesJson,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                else -> respond(
                    content = """{"message": "not found"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }
        return HttpClient(engine) {
            install(ContentNegotiation) { json(kickJson) }
        }
    }
}
