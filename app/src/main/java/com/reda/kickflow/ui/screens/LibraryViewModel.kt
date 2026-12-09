package com.reda.kickflow.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reda.kickflow.data.local.LibraryItemEntity
import com.reda.kickflow.data.repository.LibraryRepository
import com.reda.kickflow.offline.OfflineChatRepository
import com.reda.kickflow.offline.OfflineChatStatus
import com.reda.kickflow.offline.OfflineDownload
import com.reda.kickflow.offline.OfflineRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// The Library page: downloads (offline videos), watch history and saved
// videos. A list is null until its first read.
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val library: LibraryRepository,
    private val offline: OfflineRepository,
    private val offlineChat: OfflineChatRepository,
) : ViewModel() {

    // A Room failure shows an empty list instead of killing the app.
    val history: StateFlow<List<LibraryItemEntity>?> = library.history()
        .catch { emit(emptyList()) }
        .stateIn<List<LibraryItemEntity>?>(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val saved: StateFlow<List<LibraryItemEntity>?> = library.saved()
        .catch { emit(emptyList()) }
        .stateIn<List<LibraryItemEntity>?>(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val downloads: StateFlow<List<OfflineDownload>?> = offline.downloads

    // Stored replay-chat status per VOD id (empty until a chat download runs
    // or a finished download's chat is checked).
    val chatStates: StateFlow<Map<Long, OfflineChatStatus>> = offlineChat.states

    // Downloads the replay chat of a VOD that was downloaded before this
    // feature (or whose chat download was interrupted).
    fun downloadChat(download: OfflineDownload) {
        val meta = download.meta
        val videoId = meta.videoId ?: return
        val anchor = meta.replayAnchorEpochMs ?: return
        offlineChat.downloadChat(videoId, meta.channelId, anchor, meta.durationMs)
    }

    fun removeFromHistory(id: String) {
        viewModelScope.launch { runCatching { library.removeFromHistory(id) } }
    }

    fun clearHistory() {
        viewModelScope.launch { runCatching { library.clearHistory() } }
    }

    fun toggleSaved(id: String) {
        viewModelScope.launch { runCatching { library.toggleSaved(id) } }
    }

    fun pauseDownload(id: String) = offline.pause(id)

    fun resumeDownload(id: String) = offline.resume(id)

    fun retryDownload(id: String) {
        viewModelScope.launch { offline.retry(id) }
    }

    fun deleteDownload(id: String) = offline.delete(id)
}
