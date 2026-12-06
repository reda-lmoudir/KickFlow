package com.reda.kickflow.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reda.kickflow.data.repository.ChannelRepository
import com.reda.kickflow.data.repository.FollowedChannelStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

sealed interface FollowingUiState {
    data object Loading : FollowingUiState
    data class Content(val channels: List<FollowedChannelStatus>) : FollowingUiState
}

@HiltViewModel
class FollowingViewModel @Inject constructor(
    private val channelRepository: ChannelRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<FollowingUiState>(FollowingUiState.Loading)
    val uiState: StateFlow<FollowingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // A Room failure shows an empty list instead of killing the app.
            channelRepository.followedChannels()
                .catch { emit(emptyList()) }
                .collect { followed ->
                _uiState.value = FollowingUiState.Content(
                    channels = runCatching {
                        channelRepository.followedChannelsWithStatus()
                    }.getOrElse {
                        followed.map { FollowedChannelStatus(channel = it, live = null) }
                    },
                )
            }
        }
    }
}
