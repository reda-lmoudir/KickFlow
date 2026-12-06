package com.reda.kickflow.data.repository

import androidx.room.Room
import com.reda.kickflow.data.local.KickFlowDatabase
import com.reda.kickflow.player.PlaybackKind
import com.reda.kickflow.player.PlayerItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LibraryRepositoryTest {

    private lateinit var database: KickFlowDatabase
    private lateinit var repository: LibraryRepository

    private fun vod(id: Long) = PlayerItem(
        slug = "vod:xqc:$id",
        title = "Stream $id",
        streamerName = "xQc",
        thumbnailUrl = "https://img/$id.jpg",
        kind = PlaybackKind.VOD,
        durationMs = 3_600_000,
        channelSlug = "xqc",
        videoId = id,
        startTime = "2026-01-01 00:00:00",
    )

    private val live = PlayerItem(
        slug = "xqc", title = "Live!", streamerName = "xQc", thumbnailUrl = null,
        kind = PlaybackKind.LIVE,
    )

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            KickFlowDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = LibraryRepository(database.libraryDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun watchedItemsShowUpNewestFirst() = runBlocking {
        repository.recordWatch(vod(1), nowEpochMs = 100)
        repository.recordWatch(vod(2), nowEpochMs = 200)
        assertEquals(listOf("vod:xqc:2", "vod:xqc:1"), repository.history().first().map { it.id })
        assertTrue(repository.saved().first().isEmpty())
    }

    @Test
    fun watchingAgainMovesItToTheTopAndKeepsTheResumePosition() = runBlocking {
        assertEquals(0L, repository.recordWatch(vod(1), nowEpochMs = 100))
        repository.updatePosition("vod:xqc:1", 600_000, 3_600_000)
        repository.recordWatch(vod(2), nowEpochMs = 200)
        assertEquals(600_000L, repository.recordWatch(vod(1), nowEpochMs = 300))
        assertEquals("vod:xqc:1", repository.history().first().first().id)
    }

    @Test
    fun liveHasNoResumePosition() = runBlocking {
        assertEquals(0L, repository.recordWatch(live, nowEpochMs = 100))
        repository.updatePosition("xqc", 99_000, 0)
        assertEquals(0L, repository.recordWatch(live, nowEpochMs = 200))
    }

    @Test
    fun unknownDurationKeepsTheStoredOne() = runBlocking {
        repository.recordWatch(vod(1), nowEpochMs = 100)
        repository.updatePosition("vod:xqc:1", 20_000, 0)
        assertEquals(3_600_000L, repository.history().first().single().durationMs)
    }

    @Test
    fun savingAndUnsaving() = runBlocking {
        repository.recordWatch(vod(1), nowEpochMs = 100)
        assertFalse(repository.isSaved("vod:xqc:1").first())
        repository.toggleSaved("vod:xqc:1", nowEpochMs = 150)
        assertTrue(repository.isSaved("vod:xqc:1").first())
        assertEquals(listOf("vod:xqc:1"), repository.saved().first().map { it.id })
        repository.toggleSaved("vod:xqc:1")
        assertFalse(repository.isSaved("vod:xqc:1").first())
        // Still in the history, so the row is kept.
        assertEquals(1, repository.history().first().size)
    }

    @Test
    fun savingAnUnknownItemDoesNothing() = runBlocking {
        repository.toggleSaved("vod:nobody:9")
        assertTrue(repository.saved().first().isEmpty())
    }

    @Test
    fun removingFromHistoryKeepsASavedItemButNotAnUnsavedOne() = runBlocking {
        repository.recordWatch(vod(1), nowEpochMs = 100)
        repository.recordWatch(vod(2), nowEpochMs = 200)
        repository.toggleSaved("vod:xqc:1")
        repository.removeFromHistory("vod:xqc:1")
        repository.removeFromHistory("vod:xqc:2")
        assertTrue(repository.history().first().isEmpty())
        assertEquals(listOf("vod:xqc:1"), repository.saved().first().map { it.id })
    }

    @Test
    fun clearingTheHistoryKeepsSavedItemsAndForgetsTheirPosition() = runBlocking {
        repository.recordWatch(vod(1), nowEpochMs = 100)
        repository.recordWatch(vod(2), nowEpochMs = 200)
        repository.updatePosition("vod:xqc:1", 50_000, 3_600_000)
        repository.toggleSaved("vod:xqc:1")
        repository.clearHistory()
        assertTrue(repository.history().first().isEmpty())
        val saved = repository.saved().first().single()
        assertEquals("vod:xqc:1", saved.id)
        assertEquals(0L, saved.positionMs)
        assertNull(database.libraryDao().get("vod:xqc:2"))
    }

    @Test
    fun savedItemKeepsItsRouteParamsForReopening() = runBlocking {
        repository.recordWatch(vod(7), nowEpochMs = 100)
        val row = repository.history().first().single()
        assertEquals("xqc", row.channelSlug)
        assertEquals(7L, row.videoId)
        assertEquals("2026-01-01 00:00:00", row.startTime)
        assertEquals(PlaybackKind.VOD, row.playbackKind)
    }

    @Test
    fun positionToStoreRules() {
        assertNull(positionToStore(5_000, 3_600_000))
        assertEquals(60_000L, positionToStore(60_000, 3_600_000))
        // Near the end counts as finished.
        assertEquals(0L, positionToStore(3_590_000, 3_600_000))
        assertEquals(60_000L, positionToStore(60_000, 0))
    }

    @Test
    fun resumePositionRules() {
        assertNull(resumePositionOrNull(0, 3_600_000))
        assertNull(resumePositionOrNull(5_000, 3_600_000))
        assertEquals(60_000L, resumePositionOrNull(60_000, 3_600_000))
        assertNull(resumePositionOrNull(3_595_000, 3_600_000))
        assertEquals(60_000L, resumePositionOrNull(60_000, 0))
    }
}
