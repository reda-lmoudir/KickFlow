package com.reda.kickflow.player

sealed interface PlayerState {
    data object Idle : PlayerState
    data class Loading(val item: PlayerItem) : PlayerState
    data class Ready(
        val item: PlayerItem,
        val isPlaying: Boolean,
        val isMuted: Boolean,
        val isBuffering: Boolean,
        val qualities: List<VideoQuality>,
        val selectedQuality: VideoQuality?,
    ) : PlayerState
    data class Error(val item: PlayerItem?, val message: String) : PlayerState
}

sealed interface PlayerEvent {
    data class Start(val item: PlayerItem) : PlayerEvent
    data class TracksAvailable(val qualities: List<VideoQuality>) : PlayerEvent
    data object PlaybackReady : PlayerEvent
    data object Buffering : PlayerEvent
    data object Play : PlayerEvent
    data object Pause : PlayerEvent
    data class Failed(val message: String) : PlayerEvent
    data class QualitySelected(val quality: VideoQuality) : PlayerEvent
    data class MuteChanged(val muted: Boolean) : PlayerEvent
    data object Stopped : PlayerEvent
}

// Pure state machine: every player transition is a pure function of the
// previous state and one event, so it is unit-testable without ExoPlayer.
object PlayerStateMachine {

    fun reduce(state: PlayerState, event: PlayerEvent): PlayerState = when (event) {
        is PlayerEvent.Start -> PlayerState.Loading(event.item)
        is PlayerEvent.TracksAvailable -> when (state) {
            is PlayerState.Loading -> PlayerState.Ready(
                item = state.item,
                isPlaying = false,
                isMuted = false,
                isBuffering = true,
                qualities = event.qualities,
                selectedQuality = null,
            )
            is PlayerState.Ready -> state.copy(qualities = event.qualities)
            else -> state
        }
        PlayerEvent.PlaybackReady -> when (state) {
            is PlayerState.Loading -> PlayerState.Ready(
                item = state.item,
                isPlaying = true,
                isMuted = false,
                isBuffering = false,
                qualities = emptyList(),
                selectedQuality = null,
            )
            is PlayerState.Ready -> state.copy(isPlaying = true, isBuffering = false)
            else -> state
        }
        PlayerEvent.Buffering -> when (state) {
            is PlayerState.Ready -> state.copy(isBuffering = true)
            else -> state
        }
        PlayerEvent.Play -> when (state) {
            is PlayerState.Ready -> state.copy(isPlaying = true)
            else -> state
        }
        PlayerEvent.Pause -> when (state) {
            is PlayerState.Ready -> state.copy(isPlaying = false)
            else -> state
        }
        is PlayerEvent.Failed -> when (state) {
            is PlayerState.Loading -> PlayerState.Error(state.item, event.message)
            is PlayerState.Ready -> PlayerState.Error(state.item, event.message)
            is PlayerState.Error -> state
            PlayerState.Idle -> PlayerState.Error(null, event.message)
        }
        is PlayerEvent.QualitySelected -> when (state) {
            is PlayerState.Ready -> state.copy(selectedQuality = event.quality)
            else -> state
        }
        is PlayerEvent.MuteChanged -> when (state) {
            is PlayerState.Ready -> state.copy(isMuted = event.muted)
            else -> state
        }
        PlayerEvent.Stopped -> PlayerState.Idle
    }
}
