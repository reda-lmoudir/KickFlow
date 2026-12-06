package com.reda.kickflow.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reda.kickflow.data.repository.HomeFeed
import com.reda.kickflow.data.repository.HomeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Content(
        val feed: HomeFeed,
        val selectedCategoryId: Long? = null,
        val isRefreshing: Boolean = false,
    ) : HomeUiState

    data class Error(val message: String) : HomeUiState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val homeRepository: HomeRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun refresh() {
        val current = _uiState.value
        if (current is HomeUiState.Content) {
            _uiState.value = current.copy(isRefreshing = true)
            load(categoryId = current.selectedCategoryId, refreshing = true)
        } else {
            load()
        }
    }

    fun selectCategory(categoryId: Long?) {
        _uiState.value = HomeUiState.Loading
        load(categoryId = categoryId)
    }

    private fun load(categoryId: Long? = null, refreshing: Boolean = false) {
        viewModelScope.launch {
            homeRepository.homeFeed(categoryId = categoryId)
                .onSuccess { feed ->
                    _uiState.value = HomeUiState.Content(
                        feed = feed,
                        selectedCategoryId = categoryId,
                        isRefreshing = false,
                    )
                }
                .onFailure {
                    val current = _uiState.value
                    _uiState.value = if (refreshing && current is HomeUiState.Content) {
                        current.copy(isRefreshing = false)
                    } else {
                        HomeUiState.Error("Couldn't load live streams")
                    }
                }
        }
    }
}
