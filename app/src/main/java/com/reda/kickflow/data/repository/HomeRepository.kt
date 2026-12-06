package com.reda.kickflow.data.repository

import com.reda.kickflow.kick.KickMobile
import com.reda.kickflow.kick.KickWeb
import com.reda.kickflow.kick.models.Category
import com.reda.kickflow.kick.models.Livestream
import com.reda.kickflow.kick.models.toDomain
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class HomeFeed(
    val streams: List<Livestream>,
    val categories: List<Category>,
    val nextCursor: String?,
)

@Singleton
class HomeRepository @Inject constructor(
    private val kickMobile: KickMobile,
    private val kickWeb: KickWeb,
) {
    suspend fun homeFeed(categoryId: Long? = null, cursor: String? = null): Result<HomeFeed> =
        coroutineScope {
            val streamsDeferred = async { kickMobile.livestreams(categoryId = categoryId, cursor = cursor) }
            val categoriesDeferred = async { kickWeb.subcategories() }
            val streamsResult = streamsDeferred.await()
            val categoriesResult = categoriesDeferred.await()
            val page = streamsResult.getOrElse { return@coroutineScope Result.failure(it) }
            val categories = categoriesResult.getOrDefault(null)?.data?.map { it.toDomain() }.orEmpty()
            Result.success(
                HomeFeed(
                    streams = page.livestreams.map { it.toDomain() },
                    categories = categories,
                    nextCursor = page.pagination.nextCursor,
                ),
            )
        }
}
