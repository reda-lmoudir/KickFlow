package com.reda.kickflow.di

import com.reda.kickflow.data.repository.HomeRepository
import com.reda.kickflow.kick.KickMobile
import com.reda.kickflow.kick.KickWeb
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

// Sanity check: the canned MockEngine client actually serves a feed to the real repository.
class FakeNetworkModuleTest {

    @Test
    fun fakeClientServesHomeFeed() = runTest {
        val client = FakeNetworkModule.provideKickHttpClient()
        val repo = HomeRepository(KickMobile(client), KickWeb(client))
        val result = repo.homeFeed()
        assertTrue("feed failed: ${result.exceptionOrNull()}", result.isSuccess)
        val feed = result.getOrThrow()
        assertTrue(feed.streams.isNotEmpty())
        assertTrue(feed.categories.isNotEmpty())
    }
}
