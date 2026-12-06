package com.reda.kickflow.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reda.kickflow.data.repository.ChannelRepository
import com.reda.kickflow.kick.models.ChannelSearchResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data class Results(val channels: List<ChannelSearchResult>) : SearchUiState
    data object Empty : SearchUiState
    data object Error : SearchUiState
}

private const val SEARCH_DEBOUNCE_MS = 400L

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val channelRepository: ChannelRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val retryTick = MutableStateFlow(0)

    // A blank query clears at once; typing waits for a pause before hitting the network.
    val uiState: StateFlow<SearchUiState> = combine(
        _query.map { it.trim() }.debounce { if (it.isEmpty()) 0L else SEARCH_DEBOUNCE_MS }.distinctUntilChanged(),
        retryTick,
    ) { term, _ -> term }
        .flatMapLatest { term ->
            flow {
                if (term.isEmpty()) {
                    emit(SearchUiState.Idle)
                } else {
                    emit(SearchUiState.Loading)
                    val outcome = channelRepository.searchChannels(term)
                    emit(
                        when {
                            outcome.channels.isNotEmpty() -> SearchUiState.Results(outcome.channels)
                            outcome.remoteFailed -> SearchUiState.Error
                            else -> SearchUiState.Empty
                        },
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState.Idle)

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun retry() {
        retryTick.value++
    }
}
