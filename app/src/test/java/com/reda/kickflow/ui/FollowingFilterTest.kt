package com.reda.kickflow.ui

import com.reda.kickflow.ui.screens.FollowingChannel
import com.reda.kickflow.ui.screens.FollowingFilter
import com.reda.kickflow.ui.screens.applyFollowingFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class FollowingFilterTest {

    private fun channel(slug: String, live: Boolean) = FollowingChannel(
        slug = slug, name = slug, avatarUrl = null, isLive = live, title = null,
        categoryName = null, viewerCount = 0,
    )

    private val channels = listOf(
        channel("Alpha", live = true),
        channel("beta", live = false),
        channel("gamma", live = true),
    )

    @Test
    fun allKeepsEverything() {
        assertEquals(channels, applyFollowingFilter(channels, FollowingFilter.ALL))
    }

    @Test
    fun liveKeepsOnlyLiveChannels() {
        val result = applyFollowingFilter(channels, FollowingFilter.LIVE)
        assertEquals(listOf("Alpha", "gamma"), result.map { it.slug })
    }
}
