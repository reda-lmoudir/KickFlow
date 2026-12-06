package com.reda.kickflow.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reda.kickflow.kick.KickWeb
import com.reda.kickflow.kick.models.Category
import com.reda.kickflow.kick.models.SubcategoriesResponse
import com.reda.kickflow.kick.models.toDomain
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface CategoriesUiState {
    data object Loading : CategoriesUiState
    data class Content(
        val categories: List<Category>,
        val hasMore: Boolean,
        val loadingMore: Boolean = false,
    ) : CategoriesUiState

    data object Error : CategoriesUiState
}

// Merges one subcategories page into the list, dropping duplicate ids,
// and reports whether another page exists. Kick lists 18k+ categories,
// so pages are appended as the user scrolls instead of loading them all.
internal fun appendCategoryPage(
    existing: List<Category>,
    page: SubcategoriesResponse,
): Pair<List<Category>, Boolean> {
    val knownIds = existing.map { it.id }.toHashSet()
    val merged = existing + page.data.map { it.toDomain() }.filter { knownIds.add(it.id) }
    return merged to (page.nextPageUrl != null)
}

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val kickWeb: KickWeb,
) : ViewModel() {

    private val _uiState = MutableStateFlow<CategoriesUiState>(CategoriesUiState.Loading)
    val uiState: StateFlow<CategoriesUiState> = _uiState.asStateFlow()

    private var nextPage = 1

    init {
        loadPage()
    }

    fun retry() {
        _uiState.value = CategoriesUiState.Loading
        nextPage = 1
        loadPage()
    }

    fun loadMore() {
        val current = _uiState.value
        if (current !is CategoriesUiState.Content || !current.hasMore || current.loadingMore) return
        _uiState.value = current.copy(loadingMore = true)
        loadPage()
    }

    private fun loadPage() {
        viewModelScope.launch {
            kickWeb.subcategories(nextPage)
                .onSuccess { page ->
                    val current = _uiState.value
                    val existing = if (current is CategoriesUiState.Content) current.categories else emptyList()
                    val (merged, hasMore) = appendCategoryPage(existing, page)
                    nextPage++
                    _uiState.value = CategoriesUiState.Content(merged, hasMore, loadingMore = false)
                }
                .onFailure {
                    val current = _uiState.value
                    _uiState.value = if (current is CategoriesUiState.Content) {
                        current.copy(hasMore = false, loadingMore = false)
                    } else {
                        CategoriesUiState.Error
                    }
                }
        }
    }
}
