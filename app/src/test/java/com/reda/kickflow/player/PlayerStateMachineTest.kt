package com.reda.kickflow.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStateMachineTest {

    private val item = PlayerItem(
        slug = "rustyloot",
        title = "Saturday Degen Sesh",
        streamerName = "rustyloot",
        thumbnailUrl = null,
    )
    private val quality720 = VideoQuality(label = "720p60", height = 720, isAuto = false)
    private val quality1080 = VideoQuality(label = "1080p60", height = 1080, isAuto = false)

    @Test
    fun startMovesIdleToLoading() {
        val state = PlayerStateMachine.reduce(PlayerState.Idle, PlayerEvent.Start(item))
        assertEquals(PlayerState.Loading(item), state)
    }

    @Test
    fun playbackReadyMovesLoadingToReadyPlaying() {
        val state = PlayerStateMachine.reduce(
            PlayerState.Loading(item),
            PlayerEvent.PlaybackReady,
        )
        val ready = state as PlayerState.Ready
        assertEquals(item, ready.item)
        assertTrue(ready.isPlaying)
        assertFalse(ready.isBuffering)
        assertFalse(ready.isMuted)
    }

    @Test
    fun tracksAvailableMovesLoadingToReadyBufferingWithQualities() {
        val state = PlayerStateMachine.reduce(
            PlayerState.Loading(item),
            PlayerEvent.TracksAvailable(listOf(quality1080, quality720)),
        )
        val ready = state as PlayerState.Ready
        assertTrue(ready.isBuffering)
        assertEquals(listOf(quality1080, quality720), ready.qualities)
    }

    @Test
    fun tracksAvailableUpdatesQualitiesWhenReady() {
        val ready = PlayerState.Ready(item, true, false, false, emptyList(), null)
        val state = PlayerStateMachine.reduce(
            ready,
            PlayerEvent.TracksAvailable(listOf(quality720)),
        ) as PlayerState.Ready
        assertEquals(listOf(quality720), state.qualities)
        assertTrue(state.isPlaying)
    }

    @Test
    fun pauseAndPlayToggleIsPlaying() {
        val ready = PlayerState.Ready(item, true, false, false, emptyList(), null)
        val paused = PlayerStateMachine.reduce(ready, PlayerEvent.Pause) as PlayerState.Ready
        assertFalse(paused.isPlaying)
        val playing = PlayerStateMachine.reduce(paused, PlayerEvent.Play) as PlayerState.Ready
        assertTrue(playing.isPlaying)
    }

    @Test
    fun bufferingSetsFlagAndReadyClearsIt() {
        val ready = PlayerState.Ready(item, true, false, false, emptyList(), null)
        val buffering = PlayerStateMachine.reduce(ready, PlayerEvent.Buffering) as PlayerState.Ready
        assertTrue(buffering.isBuffering)
        val recovered = PlayerStateMachine.reduce(buffering, PlayerEvent.PlaybackReady) as PlayerState.Ready
        assertFalse(recovered.isBuffering)
    }

    @Test
    fun failedMovesToErrorKeepingItem() {
        val ready = PlayerState.Ready(item, true, false, false, emptyList(), null)
        val state = PlayerStateMachine.reduce(ready, PlayerEvent.Failed("boom"))
        assertEquals(PlayerState.Error(item, "boom"), state)
    }

    @Test
    fun failedWhileLoadingKeepsItem() {
        val state = PlayerStateMachine.reduce(
            PlayerState.Loading(item),
            PlayerEvent.Failed("boom"),
        )
        assertEquals(PlayerState.Error(item, "boom"), state)
    }

    @Test
    fun startFromErrorRestartsLoading() {
        val state = PlayerStateMachine.reduce(
            PlayerState.Error(item, "boom"),
            PlayerEvent.Start(item),
        )
        assertEquals(PlayerState.Loading(item), state)
    }

    @Test
    fun qualitySelectedOnlyAppliesWhenReady() {
        val ready = PlayerState.Ready(item, true, false, false, listOf(quality720), null)
        val selected = PlayerStateMachine.reduce(
            ready,
            PlayerEvent.QualitySelected(quality720),
        ) as PlayerState.Ready
        assertEquals(quality720, selected.selectedQuality)
        assertEquals(
            PlayerState.Loading(item),
            PlayerStateMachine.reduce(
                PlayerState.Loading(item),
                PlayerEvent.QualitySelected(quality720),
            ),
        )
    }

    @Test
    fun muteChangedOnlyAppliesWhenReady() {
        val ready = PlayerState.Ready(item, true, false, false, emptyList(), null)
        val muted = PlayerStateMachine.reduce(ready, PlayerEvent.MuteChanged(true)) as PlayerState.Ready
        assertTrue(muted.isMuted)
    }

    @Test
    fun stoppedReturnsToIdleFromAnyState() {
        val ready = PlayerState.Ready(item, true, false, false, emptyList(), null)
        assertEquals(PlayerState.Idle, PlayerStateMachine.reduce(ready, PlayerEvent.Stopped))
        assertEquals(
            PlayerState.Idle,
            PlayerStateMachine.reduce(PlayerState.Error(item, "boom"), PlayerEvent.Stopped),
        )
    }

    @Test
    fun playPauseIgnoredWhileLoading() {
        val loading = PlayerState.Loading(item)
        assertEquals(loading, PlayerStateMachine.reduce(loading, PlayerEvent.Pause))
        assertEquals(loading, PlayerStateMachine.reduce(loading, PlayerEvent.Play))
    }
}
