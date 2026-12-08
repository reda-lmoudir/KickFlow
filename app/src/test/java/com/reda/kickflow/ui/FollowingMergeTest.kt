package com.reda.kickflow.ui

import com.reda.kickflow.data.local.FollowedChannelEntity
import com.reda.kickflow.data.repository.FollowedChannelStatus
import com.reda.kickflow.kick.models.ChannelLiveInfo
import com.reda.kickflow.ui.screens.FollowingChannel
import com.reda.kickflow.ui.screens.mergeFollowing
import org.junit.Assert.assertEquals
import org.junit.Test

class FollowingMergeTest {

    private fun local(slug: String, viewers: Long? = null) = FollowedChannelStatus(
        channel = FollowedChannelEntity(
            slug = slug, channelId = 1, displayName = slug, avatarUrl = null, followedAtEpochMs = 0,
        ),
        live = viewers?.let {
            ChannelLiveInfo(
                title = "t", viewerCount = it, categoryName = "c", startedAtEpochMs = null, thumbnailUrl = null,
            )
        },
    )

    private fun account(slug: String, live: Boolean = false, viewers: Long = 0) = FollowingChannel(
        slug = slug, name = slug, avatarUrl = null, isLive = live, title = null,
        categoryName = null, viewerCount = viewers,
    )

    @Test
    fun localOnlyBehavesAsBefore() {
        val result = mergeFollowing(listOf(local("b"), local("a", viewers = 10), local("c", viewers = 99)))
        assertEquals(listOf("c", "a", "b"), result.map { it.slug })
    }

    @Test
    fun accountAndLocalFollowsAreCombinedWithLiveFirst() {
        val result = mergeFollowing(
            local = listOf(local("localonly", viewers = 5), local("zed")),
            account = listOf(account("acc-offline"), account("acc-live", live = true, viewers = 50)),
        )
        assertEquals(listOf("acc-live", "localonly", "acc-offline", "zed"), result.map { it.slug })
    }

    @Test
    fun aChannelFollowedInBothPlacesShowsOnceWithTheAccountEntry() {
        val result = mergeFollowing(
            local = listOf(local("Shared", viewers = 1)),
            account = listOf(account("shared", live = true, viewers = 77)),
        )
        assertEquals(1, result.size)
        assertEquals(77L, result.single().viewerCount)
    }
}
