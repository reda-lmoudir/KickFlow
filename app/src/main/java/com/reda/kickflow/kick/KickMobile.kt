package com.reda.kickflow.kick

import com.reda.kickflow.kick.models.LivestreamsPage
import com.reda.kickflow.kick.models.LivestreamsResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KickMobile @Inject constructor(
    private val httpClient: HttpClient,
) {
    suspend fun livestreams(
        limit: Int = 24,
        language: String = "en",
        categoryId: Long? = null,
        cursor: String? = null,
    ): Result<LivestreamsPage> = kickRequest {
        httpClient.get(KickEndpoints.livestreams(limit, language, categoryId, cursor))
            .body<LivestreamsResponse>().data
    }
}
