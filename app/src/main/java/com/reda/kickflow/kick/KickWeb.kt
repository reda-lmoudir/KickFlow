package com.reda.kickflow.kick

import com.reda.kickflow.kick.models.Channel
import com.reda.kickflow.kick.models.ChannelClip
import com.reda.kickflow.kick.models.ChannelClipsResponse
import com.reda.kickflow.kick.models.ChannelResponse
import com.reda.kickflow.kick.models.ChannelSearchResult
import com.reda.kickflow.kick.models.ChannelVideo
import com.reda.kickflow.kick.models.ChannelVideoDto
import com.reda.kickflow.kick.models.ClipResponse
import com.reda.kickflow.kick.models.SubcategoriesResponse
import com.reda.kickflow.kick.models.WebVideoDetailResponse
import com.reda.kickflow.kick.models.WebVideoListResponse
import com.reda.kickflow.kick.models.findByStart
import com.reda.kickflow.kick.models.parseChannelSearch
import com.reda.kickflow.kick.models.toDomain
import com.reda.kickflow.kick.models.withWebThumbnails
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.serialization.json.JsonElement
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

@Singleton
class KickWeb @Inject constructor(
    private val httpClient: HttpClient,
) {
    suspend fun subcategories(page: Int = 1): Result<SubcategoriesResponse> = kickRequest {
        httpClient.get(KickEndpoints.subcategories(page)).body()
    }

    suspend fun channel(slug: String): Result<Channel> = kickRequest {
        httpClient.get(KickEndpoints.channel(slug)).body<ChannelResponse>().toDomain()
    }

    suspend fun searchChannels(query: String): Result<List<ChannelSearchResult>> = kickRequest {
        parseChannelSearch(httpClient.get(KickEndpoints.searchChannels(query)).body<JsonElement>())
    }

    // The videos endpoint returns the currently live stream first; it is shown
    // in the channel header already, so it is filtered out here. Thumbnails
    // come from the web list (per-video stills); if that fetch fails the v2
    // thumbnails are used instead and the section still loads.
    suspend fun channelVideos(slug: String, channelId: Long, limit: Int = 10): Result<List<ChannelVideo>> =
        kickRequest {
            coroutineScope {
                val v2 = async {
                    httpClient.get(KickEndpoints.channelVideos(slug)).body<List<ChannelVideoDto>>()
                }
                val web = async {
                    runCatching {
                        httpClient.get(KickEndpoints.channelWebVideos(channelId))
                            .body<WebVideoListResponse>().data
                    }.getOrDefault(emptyList())
                }
                v2.await().withWebThumbnails(web.await())
                    .filter { !it.isLive }
                    .take(limit)
            }
        }

    // First page only (20 clips); paging the rest is a later step.
    suspend fun channelClips(slug: String): Result<List<ChannelClip>> = kickRequest {
        httpClient.get(KickEndpoints.channelClips(slug)).body<ChannelClipsResponse>()
            .clips.map { it.toDomain() }
    }

    suspend fun channelWebVideos(channelId: Long) = kickRequest {
        httpClient.get(KickEndpoints.channelWebVideos(channelId))
            .body<WebVideoListResponse>().data
    }

    suspend fun webVideo(channelId: Long, webVideoId: String) = kickRequest {
        httpClient.get(KickEndpoints.webVideo(channelId, webVideoId))
            .body<WebVideoDetailResponse>().data
    }

    suspend fun clip(clipId: String): Result<ChannelClip> = kickRequest {
        httpClient.get(KickEndpoints.clip(clipId)).body<ClipResponse>().clip.toDomain()
    }
}
