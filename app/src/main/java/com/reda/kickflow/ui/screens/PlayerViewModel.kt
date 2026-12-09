package com.reda.kickflow.ui.screens

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.reda.kickflow.data.repository.ChannelRepository
import com.reda.kickflow.data.repository.ChatRepository
import com.reda.kickflow.data.repository.PlaybackRepository
import com.reda.kickflow.data.repository.LIVE_CHAT_BUFFER
import com.reda.kickflow.data.repository.LibraryRepository
import com.reda.kickflow.data.repository.LiveStats
import com.reda.kickflow.data.repository.positionToStore
import com.reda.kickflow.offline.DownloadQuality
import com.reda.kickflow.offline.OfflineChatRepository
import com.reda.kickflow.offline.OfflineDownload
import com.reda.kickflow.offline.OfflineRepository
import com.reda.kickflow.offline.OfflineState
import com.reda.kickflow.data.repository.resumePositionOrNull
import com.reda.kickflow.data.repository.CHAT_REPLAY_WINDOW_MS
import com.reda.kickflow.data.repository.ReplayChatStore
import com.reda.kickflow.data.repository.isReplayJump
import com.reda.kickflow.data.repository.mergeChatMessages
import com.reda.kickflow.data.repository.replayFetchOrder
import com.reda.kickflow.data.repository.replayWindowStart
import com.reda.kickflow.data.repository.usableFrameEpochMs
import com.reda.kickflow.data.repository.visibleLiveMessages
import com.reda.kickflow.kick.models.ChatMessage
import com.reda.kickflow.player.PlaybackKind
import com.reda.kickflow.player.PlayerItem
import com.reda.kickflow.player.PlayerManager
import com.reda.kickflow.player.PlayerState
import com.reda.kickflow.ui.Destination
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed interface PlayerLoadState {
    data object Loading : PlayerLoadState
    data object Ready : PlayerLoadState
    data class Error(val message: String) : PlayerLoadState
}

// A pinned chat message: either the one the streamer/moderators pinned on Kick
// (byStreamer) or one the viewer pinned locally for themselves.
data class PinnedChatMessage(
    val message: ChatMessage,
    val byStreamer: Boolean,
)

// A viewer can keep a handful of messages pinned; the oldest is dropped first.
const val MAX_LOCAL_PINS = 5

// How long to wait for a recording's duration before giving up on resuming,
// and how far playback must move before its position is stored again.
private const val RESUME_WAIT_MS = 15_000L
private const val SAVE_POSITION_EVERY_MS = 10_000L

// How often the viewer count of a live stream is refreshed.
private const val LIVE_STATS_EVERY_MS = 30_000L

// Live: how many chat polls pass between refreshes of the streamer's pin.
private const val PIN_REFRESH_EVERY_TICKS = 15

// Streamer pin first, then the viewer's own pins, newest first.
fun combinePins(streamerPin: ChatMessage?, localPins: List<ChatMessage>): List<PinnedChatMessage> {
    val result = mutableListOf<PinnedChatMessage>()
    if (streamerPin != null) result += PinnedChatMessage(streamerPin, byStreamer = true)
    localPins.asReversed().forEach { pin ->
        if (streamerPin == null || pin.id != streamerPin.id) {
            result += PinnedChatMessage(pin, byStreamer = false)
        }
    }
    return result
}

// Adds a pin (no duplicates), dropping the oldest beyond the limit.
fun addLocalPin(current: List<ChatMessage>, message: ChatMessage): List<ChatMessage> {
    if (current.any { it.id == message.id }) return current
    return (current + message).takeLast(MAX_LOCAL_PINS)
}

// The "download for offline" dialog of the player.
sealed interface DownloadDialogState {
    data object Hidden : DownloadDialogState
    data object Preparing : DownloadDialogState
    data class Options(val qualities: List<DownloadQuality>, val includesChat: Boolean = false) : DownloadDialogState
    data object Failed : DownloadDialogState
}

sealed interface ChatUiState {
    data object Loading : ChatUiState
    data class Ready(
        val messages: List<ChatMessage>,
        val emotes: Map<String, String>,
    ) : ChatUiState

    data object Unavailable : ChatUiState
}

// Live chat polls the messages endpoint (Kick's Centrifugo socket is not
// reachable from this environment: the handshake returns an empty reply and
// the chatroom endpoint exposes no token). Verified live: 1s-apart polls all
// return 200 with no rate limit, and the endpoint's data refreshes in ~5s
// steps, so a 2s poll catches every update promptly.
private const val LIVE_CHAT_POLL_MS = 2_000L

// How long the first live chat paint waits for the video clock, so messages
// are not shown and then pulled back once the delay is known.
private const val LIVE_CLOCK_WAIT_MS = 1_500L

@HiltViewModel
class PlayerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val playbackRepository: PlaybackRepository,
    private val chatRepository: ChatRepository,
    private val channelRepository: ChannelRepository,
    private val libraryRepository: LibraryRepository,
    private val offlineRepository: OfflineRepository,
    private val offlineChatRepository: OfflineChatRepository,
    val playerManager: PlayerManager,
) : ViewModel() {

    private sealed interface PlaybackRequest {
        data class Live(val slug: String) : PlaybackRequest
        data class Vod(val channelSlug: String, val videoId: Long, val startTime: String) : PlaybackRequest
        data class Clip(val clipId: String) : PlaybackRequest
        // A finished download, played from the device.
        data class Offline(val id: String) : PlaybackRequest
    }

    // Route parsing is fully guarded: a mismatched route falls back to a
    // Live request with an empty slug (error screen with Retry), never a
    // throw during ViewModel creation.
    private val request: PlaybackRequest =
        runCatching { savedStateHandle.toRoute<Destination.Vod>() }.getOrNull()
            ?.let { PlaybackRequest.Vod(it.channelSlug, it.videoId, it.startTime) }
            ?: runCatching { savedStateHandle.toRoute<Destination.Clip>() }.getOrNull()
                ?.let { PlaybackRequest.Clip(it.clipId) }
            ?: runCatching { savedStateHandle.toRoute<Destination.Offline>() }.getOrNull()
                ?.let { PlaybackRequest.Offline(it.id) }
            ?: runCatching { savedStateHandle.toRoute<Destination.Player>() }.getOrNull()
                ?.let { PlaybackRequest.Live(it.slug) }
            ?: PlaybackRequest.Live("")

    // The item slug this screen plays (what PlayerItem.slug will be).
    private val requestSlug: String = when (request) {
        is PlaybackRequest.Live -> request.slug
        is PlaybackRequest.Vod -> "vod:${request.channelSlug}:${request.videoId}"
        is PlaybackRequest.Clip -> "clip:${request.clipId}"
        is PlaybackRequest.Offline -> request.id
    }

    private val _loadState = MutableStateFlow<PlayerLoadState>(PlayerLoadState.Loading)
    val loadState: StateFlow<PlayerLoadState> = _loadState.asStateFlow()

    private val _chatState = MutableStateFlow<ChatUiState>(ChatUiState.Loading)
    val chatState: StateFlow<ChatUiState> = _chatState.asStateFlow()

    // True while the chat on screen comes from the device (a downloaded
    // VOD's stored replay chat) instead of the network.
    private val _chatOffline = MutableStateFlow(false)
    val chatOffline: StateFlow<Boolean> = _chatOffline.asStateFlow()

    private val streamerPin = MutableStateFlow<ChatMessage?>(null)
    // A streamer pin the viewer closed stays closed (until a new one is pinned).
    private var dismissedStreamerPinId: String? = null
    private val localPins = MutableStateFlow<List<ChatMessage>>(emptyList())
    val pinnedMessages: StateFlow<List<PinnedChatMessage>> =
        combine(streamerPin, localPins) { streamer, local -> combinePins(streamer, local) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var emotes: Map<String, String> = emptyMap()
    private var chatJob: Job? = null
    private var chatStartJob: Job? = null
    private var followJob: Job? = null
    private var liveMessages: List<ChatMessage> = emptyList()
    private var liveLoaded = false

    private var libraryJob: Job? = null

    // Live viewer count / category, refreshed while the screen is open.
    private var liveStatsJob: Job? = null
    private val _liveStats = MutableStateFlow<LiveStats?>(null)
    val liveStats: StateFlow<LiveStats?> = _liveStats.asStateFlow()

    // This video's offline download, if any (null: not downloaded).
    val offlineStatus: StateFlow<OfflineDownload?> = offlineRepository.downloads
        .map { list -> list?.firstOrNull { it.id == requestSlug } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _downloadDialog = MutableStateFlow<DownloadDialogState>(DownloadDialogState.Hidden)
    val downloadDialog: StateFlow<DownloadDialogState> = _downloadDialog.asStateFlow()

    private val _isSaved = MutableStateFlow(false)
    val isSaved: StateFlow<Boolean> = _isSaved.asStateFlow()

    private val _isFollowed = MutableStateFlow(false)
    val isFollowed: StateFlow<Boolean> = _isFollowed.asStateFlow()

    init {
        load()
    }

    fun retry() {
        load()
    }

    fun retryChat() {
        startChat()
    }

    fun pinMessage(message: ChatMessage) {
        localPins.value = addLocalPin(localPins.value, message)
    }

    fun unpinMessage(messageId: String) {
        localPins.value = localPins.value.filterNot { it.id == messageId }
        if (streamerPin.value?.id == messageId) {
            dismissedStreamerPinId = messageId
            streamerPin.value = null
        }
    }

    fun toggleFollow() {
        val item = playerManager.currentItem ?: return
        val slug = item.channelSlug ?: return
        viewModelScope.launch {
            // A Room failure (locked DB, I/O error) must not kill the app.
            runCatching {
                if (_isFollowed.value) {
                    channelRepository.unfollow(slug)
                } else {
                    channelRepository.followChannel(
                        slug = slug,
                        channelId = item.channelId,
                        displayName = item.streamerName,
                        avatarUrl = item.streamerAvatarUrl,
                    )
                }
            }
        }
    }

    // The player's download button: start (asking for a quality), pause,
    // resume or retry, depending on where this video's download stands.
    fun onDownloadClick() {
        val item = playerManager.currentItem ?: return
        if (item.isLive) return
        when (offlineStatus.value?.state) {
            null -> beginDownload(item)
            OfflineState.QUEUED, OfflineState.DOWNLOADING -> offlineRepository.pause(item.slug)
            OfflineState.PAUSED -> offlineRepository.resume(item.slug)
            OfflineState.FAILED -> viewModelScope.launch { offlineRepository.retry(item.slug) }
            OfflineState.COMPLETED, OfflineState.REMOVING -> Unit
        }
    }

    private fun beginDownload(item: PlayerItem) {
        // The URL being played (the stream's master playlist).
        val url = playerManager.currentPlaybackUrl()
        if (url == null) {
            _downloadDialog.value = DownloadDialogState.Failed
            return
        }
        _downloadDialog.value = DownloadDialogState.Preparing
        viewModelScope.launch {
            offlineRepository.prepareQualities(item, url)
                .onSuccess {
                    _downloadDialog.value = DownloadDialogState.Options(
                        qualities = it,
                        includesChat = item.kind == PlaybackKind.VOD &&
                            item.videoId != null &&
                            item.replayAnchorEpochMs != null,
                    )
                }
                .onFailure { _downloadDialog.value = DownloadDialogState.Failed }
        }
    }

    fun confirmDownload(quality: DownloadQuality) {
        val item = playerManager.currentItem
        if (item != null) offlineRepository.startDownload(item, quality)
        _downloadDialog.value = DownloadDialogState.Hidden
    }

    fun dismissDownloadDialog() {
        _downloadDialog.value = DownloadDialogState.Hidden
    }

    private fun startLiveStats() {
        liveStatsJob?.cancel()
        _liveStats.value = null
        val item = playerManager.currentItem ?: return
        if (!item.isLive) return
        val slug = item.channelSlug ?: item.slug
        liveStatsJob = viewModelScope.launch {
            while (true) {
                delay(LIVE_STATS_EVERY_MS)
                // A failed refresh keeps the last values.
                playbackRepository.liveStats(slug).onSuccess { _liveStats.value = it }
            }
        }
    }

    // Saves/unsaves the current recording (live streams are followed, not saved).
    fun toggleSaved() {
        val item = playerManager.currentItem ?: return
        if (item.isLive) return
        viewModelScope.launch {
            // A Room failure must not kill the app.
            runCatching { libraryRepository.toggleSaved(item.slug) }
        }
    }

    // Records the item in the watch history, resumes a recording where it was
    // left (only when freshly opened, not when coming back from the
    // mini-player) and keeps its position up to date while it plays.
    private fun startLibraryTracking(allowResume: Boolean) {
        libraryJob?.cancel()
        val item = playerManager.currentItem ?: return
        libraryJob = viewModelScope.launch {
            launch {
                libraryRepository.isSaved(item.slug)
                    .catch { _isSaved.value = false }
                    .collect { _isSaved.value = it }
            }
            val stored = runCatching { libraryRepository.recordWatch(item) }.getOrDefault(0L)
            if (item.isLive) return@launch
            if (allowResume && stored > 0) {
                val ready = withTimeoutOrNull(RESUME_WAIT_MS) {
                    playerManager.position.first { it.isSeekable && it.durationMs > 0 }
                }
                if (ready != null) {
                    resumePositionOrNull(stored, ready.durationMs)?.let { playerManager.seekTo(it) }
                }
            }
            var lastSaved = -1L
            playerManager.position.collect { position ->
                if (position.durationMs <= 0) return@collect
                val toStore = positionToStore(position.positionMs, position.durationMs)
                    ?: return@collect
                if (toStore == lastSaved) return@collect
                if (lastSaved >= 0 && toStore != 0L &&
                    abs(toStore - lastSaved) < SAVE_POSITION_EVERY_MS
                ) return@collect
                lastSaved = toStore
                runCatching { libraryRepository.updatePosition(item.slug, toStore, position.durationMs) }
            }
        }
    }

    private fun load() {
        // Already playing this item (e.g. reopened from the mini-player):
        // keep the player as-is instead of re-resolving and restarting it.
        val current = playerManager.state.value
        val item = (current as? PlayerState.Ready)?.item
            ?: (current as? PlayerState.Loading)?.item
        if (item?.slug == requestSlug) {
            _loadState.value = PlayerLoadState.Ready
            startFollowState()
            startLibraryTracking(allowResume = false)
            startLiveStats()
            startChatWhenPlayerReady()
            return
        }
        _loadState.value = PlayerLoadState.Loading
        _chatState.value = ChatUiState.Loading
        viewModelScope.launch {
            val result = when (val req = request) {
                is PlaybackRequest.Live -> playbackRepository.livePlayback(req.slug)
                is PlaybackRequest.Vod -> playbackRepository.vodPlayback(req.channelSlug, req.videoId, req.startTime)
                is PlaybackRequest.Clip -> playbackRepository.clipPlayback(req.clipId)
                is PlaybackRequest.Offline -> offlineRepository.playback(req.id)
            }
            result
                .onSuccess { playback ->
                    // play() builds the ExoPlayer and starts the foreground
                    // service: either can throw on some devices, so a failure
                    // here is an error screen with Retry, never a crash.
                    runCatching { playerManager.play(playback.item, playback.playbackUrl) }
                        .onSuccess {
                            _loadState.value = PlayerLoadState.Ready
                            startFollowState()
                            startLibraryTracking(allowResume = true)
                            startLiveStats()
                            startChatWhenPlayerReady()
                        }
                        .onFailure {
                            _loadState.value = PlayerLoadState.Error("Couldn't play this stream")
                            _chatState.value = ChatUiState.Unavailable
                        }
                }
                .onFailure {
                    _loadState.value = PlayerLoadState.Error("Couldn't play this stream")
                    _chatState.value = ChatUiState.Unavailable
                }
        }
    }

    private fun startFollowState() {
        followJob?.cancel()
        val item = playerManager.currentItem ?: return
        val slug = item.channelSlug ?: return
        followJob = viewModelScope.launch {
            // A Room failure leaves the button in its current state.
            channelRepository.isFollowed(slug)
                .catch { _isFollowed.value = false }
                .collect { _isFollowed.value = it }
        }
    }

    // The video comes first: chat requests start only once the player has its
    // tracks (the surface is on screen), never while the player is still loading.
    private fun startChatWhenPlayerReady() {
        chatStartJob?.cancel()
        chatStartJob = viewModelScope.launch {
            val settled = playerManager.state.first {
                it is PlayerState.Ready || it is PlayerState.Error
            }
            if (settled is PlayerState.Ready) {
                startChat()
            } else {
                _chatState.value = ChatUiState.Unavailable
            }
        }
    }

    private fun startChat() {
        chatJob?.cancel()
        streamerPin.value = null
        _chatOffline.value = false
        val item = playerManager.currentItem ?: return
        if (item.channelId <= 0) {
            _chatState.value = ChatUiState.Unavailable
            return
        }
        // Emotes load in parallel: chat must not wait for 7TV before showing.
        viewModelScope.launch {
            runCatching { chatRepository.emotes(item.userId) }
                .onSuccess { loaded ->
                    emotes = loaded
                    val current = _chatState.value
                    if (current is ChatUiState.Ready) {
                        _chatState.value = ChatUiState.Ready(current.messages, emotes)
                    }
                }
        }
        if (item.isLive) {
            startLiveChat(item.channelId)
        } else {
            startReplayChat(item.channelId, item.replayAnchorEpochMs, item.videoId)
        }
    }

    // Shows the buffered live messages that are due at the frame on screen
    // (all of them when the stream carries no frame time).
    private fun publishLive() {
        if (!liveLoaded) return
        val frame = usableFrameEpochMs(
            frameEpochMs = playerManager.position.value.frameEpochMs,
            nowEpochMs = System.currentTimeMillis(),
        )
        val visible = visibleLiveMessages(liveMessages, frame)
        val current = (_chatState.value as? ChatUiState.Ready)?.messages
        if (current != visible) _chatState.value = ChatUiState.Ready(visible, emotes)
    }

    private fun startLiveChat(channelId: Long) {
        chatJob = viewModelScope.launch {
            // Recent history first, so the panel opens full instead of empty.
            chatRepository.liveHistory(channelId)
                .onSuccess { history ->
                    liveMessages = mergeChatMessages(liveMessages, history, LIVE_CHAT_BUFFER)
                    liveLoaded = true
                }
                .onFailure {
                    if (liveMessages.isEmpty()) {
                        _chatState.value = ChatUiState.Unavailable
                    }
                }
            // Chat follows the video, not the wall clock: wait briefly for the
            // frame time, then re-evaluate on every position tick.
            withTimeoutOrNull(LIVE_CLOCK_WAIT_MS) {
                playerManager.position.first { it.frameEpochMs > 0 }
            }
            publishLive()
            launch { playerManager.position.collect { publishLive() } }
            var tick = 0
            while (true) {
                // The whole tick is guarded: an unexpected throw inside the
                // merge or publish must stall one poll, never kill the loop
                // and the app with it. Cancellation still propagates so the
                // loop stops when the player closes.
                runCatching {
                    val known = liveMessages.mapTo(HashSet()) { it.id }
                    chatRepository.liveMessagesSince(channelId, known)
                        .onSuccess { fresh ->
                            liveMessages = mergeChatMessages(liveMessages, fresh, LIVE_CHAT_BUFFER)
                            liveLoaded = true
                            publishLive()
                        }
                        .onFailure {
                            if (liveMessages.isEmpty()) {
                                _chatState.value = ChatUiState.Unavailable
                            }
                        }
                    // The streamer's pin changes rarely: refresh it every
                    // few polls (and right away on the first). A failed
                    // refresh keeps the pin that is already shown.
                    if (tick % PIN_REFRESH_EVERY_TICKS == 0) {
                        chatRepository.pinnedMessage(channelId)
                            .onSuccess { pin ->
                                streamerPin.value = pin?.takeIf { it.id != dismissedStreamerPinId }
                            }
                    }
                    tick++
                }.onFailure {
                    if (it is kotlinx.coroutines.CancellationException) throw it
                }
                delay(LIVE_CHAT_POLL_MS)
            }
        }
    }

    private fun startReplayChat(channelId: Long, anchorEpochMs: Long?, videoId: Long?) {
        if (anchorEpochMs == null) {
            _chatState.value = ChatUiState.Unavailable
            return
        }
        // A window already stored on the device is read from the database
        // instead of the network: instant for downloaded VODs, and it also
        // works with no connection at all. Anything not stored falls back
        // to the network exactly as before.
        val store = ReplayChatStore(
            fetchWindow = { window ->
                if (videoId != null && offlineChatRepository.isWindowStored(videoId, window)) {
                    val from = anchorEpochMs + window
                    Result.success(
                        offlineChatRepository.messagesInWindow(
                            videoId,
                            from,
                            from + CHAT_REPLAY_WINDOW_MS,
                        ),
                    )
                } else {
                    chatRepository.replayWindow(channelId, anchorEpochMs, window)
                }
            },
        )
        // The "offline chat" badge: an offline playback whose VOD has
        // stored chat.
        if (request is PlaybackRequest.Offline && videoId != null) {
            viewModelScope.launch {
                _chatOffline.value = offlineChatRepository.messageCount(videoId) > 0
            }
        }
        chatJob = viewModelScope.launch {
            var prefetchJob: Job? = null
            var lastWindow = -1L
            playerManager.position.collect { position ->
                // The whole tick is guarded: a throw here (e.g. inside the
                // store) used to escape the collect and kill the app.
                runCatching {
                    val currentWindow = replayWindowStart(position.positionMs)
                    if (currentWindow != lastWindow) {
                        // A seek makes the queued prefetch stale: drop it so the
                        // new position's window is fetched first, not last.
                        if (isReplayJump(lastWindow, currentWindow)) {
                            prefetchJob?.cancel()
                            prefetchJob = null
                        }
                        store.resetAttempts(currentWindow)
                        lastWindow = currentWindow
                    }
                    store.keepBehind(currentWindow)
                    if (prefetchJob?.isActive != true) {
                        prefetchJob = launch {
                            runCatching { prefetchReplay(store, currentWindow) }
                        }
                    }
                    val resolved = store.isResolved(currentWindow)
                    val visible = store.visibleMessages(anchorEpochMs, position.positionMs)
                    when {
                        resolved || visible.isNotEmpty() -> publishReplayMessages(visible)
                        !store.canRetry(currentWindow) &&
                            _chatState.value is ChatUiState.Loading ->
                            _chatState.value = ChatUiState.Unavailable
                        // Otherwise the current window is still being fetched:
                        // stay Loading instead of flashing "No messages yet".
                    }
                }
            }
        }
    }

    // Sequential prefetch: the current window first, then a short look-behind
    // (so a seek does not land on an empty chat), then the minute ahead, one
    // request at a time. A failed window is retried on the next tick.
    private suspend fun prefetchReplay(store: ReplayChatStore, currentWindow: Long) {
        val anchor = playerManager.currentItem?.replayAnchorEpochMs ?: return
        for (window in replayFetchOrder(currentWindow)) {
            if (!store.isResolved(window) && store.canRetry(window)) {
                store.fetchOne(window)
                publishReplayMessages(
                    store.visibleMessages(anchor, playerManager.position.value.positionMs),
                )
            }
        }
    }

    private fun publishReplayMessages(visible: List<ChatMessage>) {
        val current = (_chatState.value as? ChatUiState.Ready)?.messages
        if (current != visible) _chatState.value = ChatUiState.Ready(visible, emotes)
    }
}
