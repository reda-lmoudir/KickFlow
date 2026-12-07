package com.reda.kickflow.data.repository

import com.reda.kickflow.data.local.FollowDao
import com.reda.kickflow.data.local.FollowedChannelEntity
import com.reda.kickflow.kick.KickWeb
import com.reda.kickflow.kick.models.Channel
import com.reda.kickflow.kick.models.ChannelClip
import com.reda.kickflow.kick.models.ChannelLiveInfo
import com.reda.kickflow.kick.models.ChannelSearchResult
import com.reda.kickflow.kick.models.ChannelVideo
import com.reda.kickflow.kick.models.toSearchResult
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

data class FollowedChannelStatus(
    val channel: FollowedChannelEntity,
    val live: ChannelLiveInfo?,
)

data class ChannelSearchOutcome(
    val channels: List<ChannelSearchResult>,
    val remoteFailed: Boolean,
)

private val slugShape = Regex("^[a-z0-9][a-z0-9-]{1,24}$")

@Singleton
class ChannelRepository @Inject constructor(
    private val kickWeb: KickWeb,
    private val followDao: FollowDao,
) {
    suspend fun channel(slug: String): Result<Channel> = kickWeb.channel(slug)

    suspend fun channelVideos(slug: String, channelId: Long): Result<List<ChannelVideo>> =
        kickWeb.channelVideos(slug, channelId)

    suspend fun channelClips(slug: String): Result<List<ChannelClip>> = kickWeb.channelClips(slug)

    fun isFollowed(slug: String): Flow<Boolean> = followDao.isFollowed(slug)

    suspend fun follow(channel: Channel) {
        followDao.insert(
            FollowedChannelEntity(
                slug = channel.slug,
                channelId = channel.id,
                displayName = channel.username,
                avatarUrl = channel.avatarUrl,
                followedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    // Follow from places that only have the channel's basics (e.g. the player).
    suspend fun followChannel(
        slug: String,
        channelId: Long,
        displayName: String,
        avatarUrl: String?,
    ) {
        followDao.insert(
            FollowedChannelEntity(
                slug = slug,
                channelId = channelId,
                displayName = displayName,
                avatarUrl = avatarUrl,
                followedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun unfollow(slug: String) {
        followDao.delete(slug)
    }

    fun followedChannels(): Flow<List<FollowedChannelEntity>> = followDao.observeAll()

    // A failed status fetch means "treat as offline", never a failed list.
    suspend fun followedChannelsWithStatus(): List<FollowedChannelStatus> = coroutineScope {
        followDao.observeAll().first().map { entity ->
            async {
                FollowedChannelStatus(
                    channel = entity,
                    live = kickWeb.channel(entity.slug).getOrNull()?.live,
                )
            }
        }.map { it.await() }
    }

    // The live status of the given channels (each one its own request). A
    // failed fetch means "treat as offline".
    suspend fun statusFor(entities: List<FollowedChannelEntity>): List<FollowedChannelStatus> =
        coroutineScope {
            entities.map { entity ->
                async {
                    FollowedChannelStatus(
                        channel = entity,
                        live = kickWeb.channel(entity.slug).getOrNull()?.live,
                    )
                }
            }.map { it.await() }
        }

    // Followed channels that match come first; if Kick's search fails they
    // still show, and only a failure with nothing local to show is an error.
    suspend fun searchChannels(query: String): ChannelSearchOutcome {
        val term = query.trim().removePrefix("@").replace(Regex("\\s+"), " ")
        if (term.isEmpty()) return ChannelSearchOutcome(emptyList(), remoteFailed = false)

        val followed = followDao.observeAll().first().filter {
            it.displayName.contains(term, ignoreCase = true) ||
                it.slug.contains(term, ignoreCase = true)
        }

        var remoteFailed = false
        var remote = kickWeb.searchChannels(term).getOrElse { remoteFailed = true; emptyList() }
        if (remote.isEmpty() && !remoteFailed && term.contains(' ')) {
            remote = kickWeb.searchChannels(term.replace(" ", "")).getOrElse { emptyList() }
        }
        if (remote.isEmpty() && followed.isEmpty()) {
            val slug = term.lowercase().replace('_', '-')
            if (slugShape.matches(slug)) {
                kickWeb.channel(slug).getOrNull()?.let { remote = listOf(it.toSearchResult()) }
            }
        }

        val remoteBySlug = remote.associateBy { it.slug }
        val followedResults = followed.map {
            remoteBySlug[it.slug] ?: ChannelSearchResult(
                slug = it.slug,
                username = it.displayName,
                avatarUrl = it.avatarUrl,
                isLive = false,
                verified = false,
            )
        }
        val followedSlugs = followed.map { it.slug }.toSet()
        val merged = followedResults + remote.filter { it.slug !in followedSlugs }
        return ChannelSearchOutcome(merged, remoteFailed = remoteFailed && merged.isEmpty())
    }
}
