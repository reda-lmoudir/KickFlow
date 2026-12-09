package com.reda.kickflow.offline

import android.content.Context
import android.net.Uri
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.reda.kickflow.player.PlaybackKind
import com.reda.kickflow.player.PlayerItem
import com.reda.kickflow.player.ResolvedPlayback
import com.reda.kickflow.service.OfflineDownloadService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

private const val STOP_REASON_USER = 1

private val metaJson = Json { ignoreUnknownKeys = true }

// Offline videos: starting, pausing, resuming and deleting downloads, and the
// live list of them (null until the first read). The downloads themselves are
// done by Media3's DownloadManager inside OfflineDownloadService.
@Singleton
class OfflineRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storage: OfflineStorage,
    private val offlineChat: OfflineChatRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var refreshJob: Job? = null

    private val _downloads = MutableStateFlow<List<OfflineDownload>?>(null)
    val downloads: StateFlow<List<OfflineDownload>?> = _downloads.asStateFlow()

    private val listener = object : DownloadManager.Listener {
        override fun onInitialized(downloadManager: DownloadManager) = refresh()

        override fun onDownloadChanged(
            downloadManager: DownloadManager,
            download: Download,
            finalException: Exception?,
        ) = refresh()

        override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) =
            refresh()
    }

    init {
        runCatching { storage.downloadManager.addListener(listener) }
        refresh()
        // Progress is not broadcast: while something is active, re-read every second.
        scope.launch {
            while (isActive) {
                delay(1_000)
                val active = runCatching {
                    storage.downloadManager.currentDownloads.isNotEmpty()
                }.getOrDefault(false)
                if (active) refresh()
            }
        }
    }

    private fun refresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            val list = runCatching { withContext(Dispatchers.IO) { readDownloads() } }
                .getOrNull() ?: return@launch
            _downloads.value = list
            // A finished video whose chat is incomplete resumes its chat
            // download (e.g. the app was killed halfway through it).
            list.filter { it.state == OfflineState.COMPLETED }
                .forEach { offlineChat.ensureChatFor(it.meta) }
        }
    }

    private fun readDownloads(): List<OfflineDownload> {
        val result = mutableListOf<OfflineDownload>()
        storage.downloadManager.downloadIndex.getDownloads().use { cursor ->
            while (cursor.moveToNext()) {
                toOfflineDownload(cursor.download)?.let { result += it }
            }
        }
        return result.sortedByDescending { it.meta.createdAtEpochMs }
    }

    private fun toOfflineDownload(download: Download): OfflineDownload? {
        val data = download.request.data
        val meta = runCatching {
            metaJson.decodeFromString(OfflineMeta.serializer(), String(data, Charsets.UTF_8))
        }.getOrNull() ?: return null
        val state = offlineStateOf(download.state)
        val percent = download.percentDownloaded
        val progress = when {
            state == OfflineState.COMPLETED -> 1f
            percent < 0f -> 0f
            else -> (percent / 100f).coerceIn(0f, 1f)
        }
        return OfflineDownload(
            id = download.request.id,
            meta = meta,
            state = state,
            progress = progress,
            bytesDownloaded = download.bytesDownloaded,
        )
    }

    // The qualities the viewer can choose from for this video. Needs the
    // network (it reads the stream's master playlist).
    suspend fun prepareQualities(item: PlayerItem, url: String): Result<List<DownloadQuality>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!url.contains(".m3u8", ignoreCase = true)) {
                    downloadQualities(emptyList(), url, item.durationMs)
                } else {
                    downloadQualities(parseHlsVariants(fetchText(url), url), url, item.durationMs)
                }
            }
        }

    private fun fetchText(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        try {
            if (connection.responseCode !in 200..299) {
                throw IOException("HTTP ${connection.responseCode}")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    // Queues the download; the service shows its progress in a notification.
    fun startDownload(item: PlayerItem, quality: DownloadQuality) {
        val meta = OfflineMeta(
            title = item.title,
            streamerName = item.streamerName,
            thumbnailUrl = item.thumbnailUrl,
            avatarUrl = item.streamerAvatarUrl,
            kind = item.kind.name,
            durationMs = item.durationMs,
            channelId = item.channelId,
            userId = item.userId,
            replayAnchorEpochMs = item.replayAnchorEpochMs,
            channelSlug = item.channelSlug,
            videoId = item.videoId,
            startTime = item.startTime,
            clipId = item.clipId,
            playbackUrl = quality.url,
            qualityLabel = quality.label,
            createdAtEpochMs = System.currentTimeMillis(),
        )
        val builder = DownloadRequest.Builder(item.slug, Uri.parse(quality.url))
            .setData(metaJson.encodeToString(OfflineMeta.serializer(), meta).toByteArray())
        if (quality.url.contains(".m3u8", ignoreCase = true)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        runCatching {
            DownloadService.sendAddDownload(
                context,
                OfflineDownloadService::class.java,
                builder.build(),
                false,
            )
        }
        // The VOD's replay chat downloads alongside the video, so it is
        // there when the video is watched offline. Clips are excluded: their
        // chat is short-lived and the download is about the video.
        if (item.kind == PlaybackKind.VOD && item.videoId != null &&
            item.replayAnchorEpochMs != null && item.durationMs > 0
        ) {
            offlineChat.downloadChat(
                item.videoId,
                item.channelId,
                item.replayAnchorEpochMs,
                item.durationMs,
            )
        }
    }

    fun pause(id: String) {
        runCatching {
            DownloadService.sendSetStopReason(
                context, OfflineDownloadService::class.java, id, STOP_REASON_USER, false,
            )
        }
    }

    fun resume(id: String) {
        runCatching {
            DownloadService.sendSetStopReason(
                context, OfflineDownloadService::class.java, id, Download.STOP_REASON_NONE, false,
            )
        }
    }

    fun delete(id: String) {
        // The stored chat goes with the video.
        _downloads.value?.firstOrNull { it.id == id }?.meta?.videoId
            ?.let { offlineChat.deleteChat(it) }
        runCatching {
            DownloadService.sendRemoveDownload(
                context, OfflineDownloadService::class.java, id, false,
            )
        }
    }

    // Queues a failed download again with its original request.
    suspend fun retry(id: String) {
        val request = runCatching {
            withContext(Dispatchers.IO) { storage.downloadManager.downloadIndex.getDownload(id)?.request }
        }.getOrNull() ?: return
        runCatching {
            DownloadService.sendAddDownload(context, OfflineDownloadService::class.java, request, false)
        }
    }

    // What the player needs to play a finished download without the network.
    suspend fun playback(id: String): Result<ResolvedPlayback> = withContext(Dispatchers.IO) {
        runCatching {
            val download = storage.downloadManager.downloadIndex.getDownload(id)
                ?: error("Not downloaded")
            check(download.state == Download.STATE_COMPLETED) { "Download is not complete" }
            val meta = metaJson.decodeFromString(
                OfflineMeta.serializer(),
                String(download.request.data, Charsets.UTF_8),
            )
            ResolvedPlayback(item = meta.toPlayerItem(id), playbackUrl = meta.playbackUrl)
        }
    }
}
