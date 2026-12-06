package com.reda.kickflow.ui.screens

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.reda.kickflow.data.repository.ChannelRepository
import com.reda.kickflow.kick.models.Channel
import com.reda.kickflow.kick.models.ChannelClip
import com.reda.kickflow.kick.models.ChannelVideo
import com.reda.kickflow.ui.Destination
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface ChannelSectionState<out T> {
    data object Loading : ChannelSectionState<Nothing>
    data class Loaded<T>(val items: List<T>) : ChannelSectionState<T>
    data object Failed : ChannelSectionState<Nothing>
}

sealed interface ChannelUiState {
    data object Loading : ChannelUiState
    data class Content(
        val channel: Channel,
        val isFollowed: Boolean,
        val videos: ChannelSectionState<ChannelVideo> = ChannelSectionState.Loading,
        val clips: ChannelSectionState<ChannelClip> = ChannelSectionState.Loading,
    ) : ChannelUiState
    data class Error(val message: String) : ChannelUiState
}

@HiltViewModel
class ChannelViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val channelRepository: ChannelRepository,
) : ViewModel() {

    private val slug: String = savedStateHandle.toRoute<Destination.Channel>().slug

    private val _uiState = MutableStateFlow<ChannelUiState>(ChannelUiState.Loading)
    val uiState: StateFlow<ChannelUiState> = _uiState.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            // A Room failure leaves the button in its current state.
            channelRepository.isFollowed(slug)
                .catch { }
                .collect { followed ->
                    val current = _uiState.value
                    if (current is ChannelUiState.Content) {
                        _uiState.value = current.copy(isFollowed = followed)
                    }
                }
        }
    }

    fun refresh() {
        load()
    }

    fun toggleFollow() {
        val current = _uiState.value
        if (current !is ChannelUiState.Content) return
        viewModelScope.launch {
            // A Room failure (locked DB, I/O error) must not kill the app.
            runCatching {
                if (current.isFollowed) {
                    channelRepository.unfollow(slug)
                } else {
                    channelRepository.follow(current.channel)
                }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            channelRepository.channel(slug)
                .onSuccess { channel ->
                    _uiState.value = ChannelUiState.Content(
                        channel = channel,
                        // Reading the follow flag can throw on a DB error;
                        // fall back to "not followed" instead of crashing.
                        isFollowed = runCatching {
                            channelRepository.isFollowed(slug).first()
                        }.getOrDefault(false),
                    )
                    loadSections()
                }
                .onFailure {
                    _uiState.value = ChannelUiState.Error("Couldn't load channel")
                }
        }
    }

    private fun loadSections() {
        val channelId = (_uiState.value as? ChannelUiState.Content)?.channel?.id ?: return
        viewModelScope.launch {
            val videos = async { channelRepository.channelVideos(slug, channelId) }
            val clips = async { channelRepository.channelClips(slug) }
            val videosState = videos.await().fold(
                onSuccess = { ChannelSectionState.Loaded(it) },
                onFailure = { ChannelSectionState.Failed },
            )
            val clipsState = clips.await().fold(
                onSuccess = { ChannelSectionState.Loaded(it) },
                onFailure = { ChannelSectionState.Failed },
            )
            val current = _uiState.value
            if (current is ChannelUiState.Content) {
                _uiState.value = current.copy(videos = videosState, clips = clipsState)
            }
        }
    }
}
