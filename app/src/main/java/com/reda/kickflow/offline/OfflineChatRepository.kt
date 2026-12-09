package com.reda.kickflow.offline

import com.reda.kickflow.data.local.OfflineChatDao
import com.reda.kickflow.data.local.OfflineChatWindowEntity
import com.reda.kickflow.data.local.toChatMessage
import com.reda.kickflow.data.local.toOfflineEntity
import com.reda.kickflow.data.repository.CHAT_REPLAY_WINDOW_MS
import com.reda.kickflow.data.repository.ChatRepository
import com.reda.kickflow.kick.models.ChatMessage
import com.reda.kickflow.player.PlaybackKind
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// Windows fetched in parallel per batch: 8 concurrent 5s-window requests
// keep a 3-hour VOD under a minute without hammering the endpoint.
const val OFFLINE_CHAT_PARALLELISM = 8

// The replay windows covering a VOD: 0, 5s, 10s, ... up to its duration.
fun chatDownloadWindows(durationMs: Long): List<Long> {
    if (durationMs <= 0) return emptyList()
    val count = ((durationMs + CHAT_REPLAY_WINDOW_MS - 1) / CHAT_REPLAY_WINDOW_MS).toInt()
    return (0 until count).map { it * CHAT_REPLAY_WINDOW_MS }
}

sealed interface OfflineChatStatus {
    data object NotDownloaded : OfflineChatStatus
    data class Downloading(val progress: Float) : OfflineChatStatus
    data class Completed(val messageCount: Int) : OfflineChatStatus
}

// Downloads a VOD's replay chat for offline playback and serves the stored
// messages back to the player. Chat is keyed by the VOD id and stored with
// the messages' absolute timestamps, so playback sync is exactly the same
// math as the live replay path — no re-timing, no drift.
@Singleton
class OfflineChatRepository @Inject constructor(
    private val chatRepository: ChatRepository,
    private val dao: OfflineChatDao,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = mutableMapOf<Long, Job>()

    // Videos whose stored chat was already verified complete this process:
    // their DB is not re-checked on every downloads refresh.
    private val knownComplete = mutableSetOf<Long>()

    private val _states = MutableStateFlow<Map<Long, OfflineChatStatus>>(emptyMap())
    val states: StateFlow<Map<Long, OfflineChatStatus>> = _states.asStateFlow()

    private fun setState(videoId: Long, status: OfflineChatStatus) {
        _states.value = _states.value + (videoId to status)
    }

    fun statusOf(videoId: Long): OfflineChatStatus =
        _states.value[videoId] ?: OfflineChatStatus.NotDownloaded

    // Starts (or resumes) the chat download for a VOD. A running job is
    // left alone; a finished one is not restarted.
    fun downloadChat(videoId: Long, channelId: Long, anchorEpochMs: Long, durationMs: Long) {
        if (jobs[videoId]?.isActive == true) return
        if (videoId in knownComplete) return
        if (statusOf(videoId) is OfflineChatStatus.Completed) return
        val windows = chatDownloadWindows(durationMs)
        if (windows.isEmpty()) return
        jobs[videoId] = scope.launch {
            try {
                runDownload(videoId, channelId, anchorEpochMs, windows)
            } finally {
                jobs.remove(videoId)
            }
        }
    }

    private suspend fun runDownload(
        videoId: Long,
        channelId: Long,
        anchorEpochMs: Long,
        windows: List<Long>,
    ) {
        val done = dao.completedWindows(videoId).toHashSet()
        val remaining = windows.filter { it !in done }
        if (remaining.isEmpty()) {
            setState(videoId, OfflineChatStatus.Completed(dao.messageCount(videoId)))
            knownComplete += videoId
            return
        }
        val total = windows.size
        var fetched = done.size
        setState(videoId, OfflineChatStatus.Downloading(fetched.toFloat() / total))
        var failed = false
        for (batch in remaining.chunked(OFFLINE_CHAT_PARALLELISM)) {
            val results = coroutineScope {
                batch.map { window ->
                    async {
                        chatRepository.replayWindow(channelId, anchorEpochMs, window)
                            .onSuccess { messages ->
                                val entities = messages.mapNotNull { it.toOfflineEntity(videoId) }
                                dao.insertMessages(entities)
                                dao.insertWindow(OfflineChatWindowEntity(videoId, window))
                            }
                    }
                }.awaitAll()
            }
            // A failed window stays unmarked, so a later resume re-fetches it.
            val ok = results.count { it.isSuccess }
            fetched += ok
            if (ok < batch.size) failed = true
            // Progress updates are throttled to one per completed batch.
            setState(videoId, OfflineChatStatus.Downloading(fetched.toFloat() / total))
        }
        if (dao.completedWindows(videoId).size >= total) {
            setState(videoId, OfflineChatStatus.Completed(dao.messageCount(videoId)))
            knownComplete += videoId
        } else if (failed) {
            // Partial progress is kept in the database: the next downloadChat
            // call resumes from the windows still missing.
            setState(videoId, OfflineChatStatus.NotDownloaded)
        }
    }

    // Best-effort resume for a finished video download whose chat is
    // incomplete: called when the downloads list refreshes. Never throws.
    fun ensureChatFor(meta: OfflineMeta) {
        val videoId = meta.videoId ?: return
        val anchor = meta.replayAnchorEpochMs ?: return
        if (meta.kind != PlaybackKind.VOD.name) return
        if (videoId in knownComplete) return
        if (jobs[videoId]?.isActive == true) return
        if (statusOf(videoId) is OfflineChatStatus.Completed) return
        scope.launch {
            runCatching {
                val total = chatDownloadWindows(meta.durationMs).size
                if (total == 0) return@launch
                if (dao.completedWindows(videoId).size >= total) {
                    setState(videoId, OfflineChatStatus.Completed(dao.messageCount(videoId)))
                    knownComplete += videoId
                } else {
                    downloadChat(videoId, meta.channelId, anchor, meta.durationMs)
                }
            }
        }
    }

    // The stored messages of one replay window, oldest first.
    suspend fun messagesInWindow(videoId: Long, fromEpochMs: Long, toEpochMs: Long): List<ChatMessage> =
        runCatching { dao.messagesInWindow(videoId, fromEpochMs, toEpochMs).map { it.toChatMessage() } }
            .getOrDefault(emptyList())

    suspend fun isWindowStored(videoId: Long, windowStartMs: Long): Boolean =
        runCatching { dao.isWindowDone(videoId, windowStartMs) }.getOrDefault(false)

    suspend fun messageCount(videoId: Long): Int =
        runCatching { dao.messageCount(videoId) }.getOrDefault(0)

    // Deletes a video's stored chat (when its download is deleted).
    fun deleteChat(videoId: Long) {
        jobs[videoId]?.cancel()
        jobs.remove(videoId)
        knownComplete.remove(videoId)
        setState(videoId, OfflineChatStatus.NotDownloaded)
        scope.launch {
            runCatching {
                dao.deleteMessages(videoId)
                dao.deleteWindows(videoId)
            }
        }
    }
}
