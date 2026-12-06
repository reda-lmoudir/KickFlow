package com.reda.kickflow.data.local

import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FollowDaoTest {

    private lateinit var database: KickFlowDatabase
    private lateinit var dao: FollowDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            KickFlowDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = database.followDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun followPersistsAndUnfollowRemoves() = runBlocking {
        val channel = FollowedChannelEntity(
            slug = "xqc",
            channelId = 668,
            displayName = "xQc",
            avatarUrl = null,
            followedAtEpochMs = 1_000,
        )
        assertFalse(dao.isFollowed("xqc").first())
        assertTrue(dao.observeAll().first().isEmpty())

        dao.insert(channel)
        assertTrue(dao.isFollowed("xqc").first())
        assertEquals(listOf(channel), dao.observeAll().first())

        dao.delete("xqc")
        assertFalse(dao.isFollowed("xqc").first())
        assertTrue(dao.observeAll().first().isEmpty())
    }

    @Test
    fun followsAreOrderedNewestFirst() = runBlocking {
        dao.insert(
            FollowedChannelEntity("a", 1, "A", null, 1_000),
        )
        dao.insert(
            FollowedChannelEntity("b", 2, "B", null, 2_000),
        )
        assertEquals(listOf("b", "a"), dao.observeAll().first().map { it.slug })
    }
}
