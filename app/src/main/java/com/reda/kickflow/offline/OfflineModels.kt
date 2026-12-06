package com.reda.kickflow.offline

import androidx.media3.exoplayer.offline.Download
import com.reda.kickflow.player.PlaybackKind
import com.reda.kickflow.player.PlayerItem
import java.net.URI
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

// What is stored with each download (inside the DownloadRequest, so the
// DownloadManager's own database is the only source of truth): enough to
// list it in the Library and to play it again without the network.
@Serializable
data class OfflineMeta(
    val title: String,
    val streamerName: String,
    val thumbnailUrl: String? = null,
    val avatarUrl: String? = null,
    val kind: String,
    val durationMs: Long = 0,
    val channelId: Long = 0,
    val userId: Long = 0,
    val replayAnchorEpochMs: Long? = null,
    val channelSlug: String? = null,
    val videoId: Long? = null,
    val startTime: String? = null,
    val clipId: String? = null,
    // The exact media URL that was downloaded (the chosen quality's playlist).
    val playbackUrl: String,
    val qualityLabel: String,
    val createdAtEpochMs: Long,
) {
    fun toPlayerItem(id: String): PlayerItem = PlayerItem(
        slug = id,
        title = title,
        streamerName = streamerName,
        thumbnailUrl = thumbnailUrl,
        kind = runCatching { PlaybackKind.valueOf(kind) }.getOrDefault(PlaybackKind.VOD),
        durationMs = durationMs,
        streamerAvatarUrl = avatarUrl,
        channelId = channelId,
        userId = userId,
        replayAnchorEpochMs = replayAnchorEpochMs,
        channelSlug = channelSlug,
        videoId = videoId,
        startTime = startTime,
        clipId = clipId,
    )
}

enum class OfflineState { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, REMOVING }

data class OfflineDownload(
    val id: String,
    val meta: OfflineMeta,
    val state: OfflineState,
    // 0..1; 0 while unknown.
    val progress: Float,
    val bytesDownloaded: Long,
)

fun offlineStateOf(downloadState: Int): OfflineState = when (downloadState) {
    Download.STATE_COMPLETED -> OfflineState.COMPLETED
    Download.STATE_FAILED -> OfflineState.FAILED
    Download.STATE_REMOVING -> OfflineState.REMOVING
    Download.STATE_STOPPED -> OfflineState.PAUSED
    Download.STATE_DOWNLOADING, Download.STATE_RESTARTING -> OfflineState.DOWNLOADING
    else -> OfflineState.QUEUED
}

// One quality the viewer can pick for a download.
data class DownloadQuality(
    val label: String,
    val height: Int,
    val bandwidthBitsPerSec: Long,
    // The playlist to download for this quality.
    val url: String,
    // Rough size from bandwidth x duration; 0 when it cannot be estimated.
    val estimatedBytes: Long,
)

data class HlsVariant(
    val url: String,
    val bandwidth: Long,
    val height: Int,
    val frameRate: Double?,
)

private val attributeRegex = Regex("""([A-Z0-9-]+)=("[^"]*"|[^,]*)""")

private fun parseAttributes(text: String): Map<String, String> =
    attributeRegex.findAll(text).associate { match ->
        match.groupValues[1] to match.groupValues[2].trim().trim('"')
    }

private fun resolveUrl(base: String, reference: String): String =
    runCatching { URI(base).resolve(reference).toString() }.getOrDefault(reference)

// The variants of an HLS master playlist (#EXT-X-STREAM-INF + its URI line).
// A media playlist has none: the result is empty.
fun parseHlsVariants(playlist: String, baseUrl: String): List<HlsVariant> {
    val lines = playlist.lines().map { it.trim() }
    val variants = mutableListOf<HlsVariant>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        if (line.startsWith("#EXT-X-STREAM-INF:")) {
            val attributes = parseAttributes(line.removePrefix("#EXT-X-STREAM-INF:"))
            var j = i + 1
            while (j < lines.size && (lines[j].isEmpty() || lines[j].startsWith("#"))) j++
            if (j < lines.size) {
                variants += HlsVariant(
                    url = resolveUrl(baseUrl, lines[j]),
                    bandwidth = attributes["BANDWIDTH"]?.toLongOrNull() ?: 0L,
                    height = attributes["RESOLUTION"]?.substringAfter('x', "")?.toIntOrNull() ?: 0,
                    frameRate = attributes["FRAME-RATE"]?.toDoubleOrNull(),
                )
                i = j
            }
        }
        i++
    }
    return variants
}

// The choices shown to the viewer, best first; audio-only variants are left
// out. Without video variants (a media playlist or a plain file) there is one
// choice: the original URL.
fun downloadQualities(
    variants: List<HlsVariant>,
    originalUrl: String,
    durationMs: Long,
): List<DownloadQuality> {
    val video = variants.filter { it.height > 0 }
    if (video.isEmpty()) {
        return listOf(DownloadQuality("Original", 0, 0L, originalUrl, 0L))
    }
    return video
        .groupBy { it.height }
        .map { (_, group) -> group.maxBy { it.bandwidth } }
        .sortedByDescending { it.height }
        .map { variant ->
            val fps = variant.frameRate
            val label = if (fps != null && fps >= 50) {
                "${variant.height}p${fps.roundToInt()}"
            } else {
                "${variant.height}p"
            }
            DownloadQuality(
                label = label,
                height = variant.height,
                bandwidthBitsPerSec = variant.bandwidth,
                url = variant.url,
                estimatedBytes = if (durationMs > 0 && variant.bandwidth > 0) {
                    variant.bandwidth * durationMs / 8_000
                } else {
                    0L
                },
            )
        }
}
