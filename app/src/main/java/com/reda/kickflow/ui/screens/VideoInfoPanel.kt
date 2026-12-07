package com.reda.kickflow.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.reda.kickflow.R
import com.reda.kickflow.data.repository.LiveStats
import com.reda.kickflow.offline.OfflineDownload
import com.reda.kickflow.offline.OfflineState
import com.reda.kickflow.player.PlaybackKind
import com.reda.kickflow.player.PlayerItem
import com.reda.kickflow.ui.formatDate
import com.reda.kickflow.ui.formatDurationMs
import com.reda.kickflow.ui.formatViewerCount
import com.reda.kickflow.ui.theme.LiveRed
import kotlinx.coroutines.delay

// "2h 13m" / "45m" — how long a stream has been live, to the minute.
fun formatUptime(elapsedMs: Long): String {
    val minutes = (elapsedMs / 60_000).coerceAtLeast(0)
    val hours = minutes / 60
    return if (hours > 0) "${hours}h ${minutes % 60}m" else "${minutes}m"
}

// The kick.com page to share for a video: its channel.
fun shareUrlFor(item: PlayerItem): String? =
    item.channelSlug?.takeIf { it.isNotBlank() }?.let { "https://kick.com/$it" }

// The information under the video, after the big players: the title (tap to
// expand), a line of facts that fits the kind of video (live: viewers and how
// long it has been live; past broadcast: date, length, views; clip: date and
// length), the category, the channel with Follow, and a row of actions.
@Composable
fun VideoInfoPanel(
    item: PlayerItem,
    liveStats: LiveStats?,
    isFollowed: Boolean,
    onToggleFollow: () -> Unit,
    isSaved: Boolean,
    onToggleSaved: () -> Unit,
    download: OfflineDownload?,
    onDownloadClick: () -> Unit,
    onChannelClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var titleExpanded by rememberSaveable { mutableStateOf(false) }
    val category = liveStats?.categoryName ?: item.categoryName
    val viewers = liveStats?.viewerCount ?: item.viewerCount

    Column(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)) {
            Text(
                text = item.title.ifBlank { item.streamerName },
                style = MaterialTheme.typography.titleMedium,
                maxLines = if (titleExpanded) 8 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { titleExpanded = !titleExpanded },
            )
            FactsLine(item = item, viewers = viewers)
            if (!category.isNullOrBlank()) {
                Text(
                    text = category,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        ChannelRow(
            item = item,
            isFollowed = isFollowed,
            onToggleFollow = onToggleFollow,
            onChannelClick = onChannelClick,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!item.isLive) {
                FilterChip(
                    selected = isSaved,
                    onClick = onToggleSaved,
                    label = {
                        Text(stringResource(if (isSaved) R.string.player_saved else R.string.player_save))
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                DownloadChip(download = download, onClick = onDownloadClick)
            }
            val shareUrl = shareUrlFor(item)
            if (shareUrl != null) {
                AssistChip(
                    onClick = {
                        runCatching {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareUrl)
                            }
                            context.startActivity(Intent.createChooser(send, null))
                        }
                    },
                    label = { Text(stringResource(R.string.player_share)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
}

// Live: "● 12.3K watching · Live for 2h 13m". Recordings: kind, date, length,
// views — only what is known.
@Composable
private fun FactsLine(item: PlayerItem, viewers: Long) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    if (item.isLive) {
        // The uptime moves on by itself, once a minute.
        val now by produceState(initialValue = System.currentTimeMillis()) {
            while (true) {
                delay(30_000)
                value = System.currentTimeMillis()
            }
        }
        val started = item.startedAtEpochMs
        Row(
            modifier = Modifier.padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(LiveRed, CircleShape),
            )
            Spacer(modifier = Modifier.width(6.dp))
            val parts = buildList {
                if (viewers > 0) {
                    add(stringResource(R.string.player_info_watching, formatViewerCount(viewers)))
                }
                if (started != null && now > started) {
                    add(stringResource(R.string.player_info_live_for, formatUptime(now - started)))
                }
            }
            Text(
                text = parts.joinToString(" · ").ifEmpty { stringResource(R.string.live_badge) },
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
    } else {
        val kind = stringResource(
            if (item.kind == PlaybackKind.CLIP) R.string.library_kind_clip else R.string.library_kind_vod,
        )
        val parts = buildList {
            add(kind)
            item.replayAnchorEpochMs?.let { add(formatDate(it)) }
            if (item.durationMs > 0) add(formatDurationMs(item.durationMs))
            if (item.viewCount > 0) {
                add(stringResource(R.string.player_info_views, formatViewerCount(item.viewCount)))
            }
        }
        Text(
            text = parts.filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun ChannelRow(
    item: PlayerItem,
    isFollowed: Boolean,
    onToggleFollow: () -> Unit,
    onChannelClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val avatarUrl = item.streamerAvatarUrl
        if (avatarUrl != null) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = null,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onChannelClick),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onChannelClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = item.streamerName.firstOrNull()?.toString().orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onChannelClick),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.streamerName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.verified) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            if (item.followerCount > 0) {
                Text(
                    text = stringResource(
                        R.string.player_info_followers,
                        formatViewerCount(item.followerCount),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (item.channelSlug != null) {
            Spacer(modifier = Modifier.width(8.dp))
            if (isFollowed) {
                OutlinedButton(onClick = onToggleFollow) {
                    Text(text = stringResource(R.string.channel_following))
                }
            } else {
                Button(onClick = onToggleFollow) {
                    Text(text = stringResource(R.string.channel_follow))
                }
            }
        }
    }
}

// Download as a chip: start, progress (tap to pause), resume, retry, done.
@Composable
private fun DownloadChip(download: OfflineDownload?, onClick: () -> Unit) {
    val state = download?.state
    val label = when (state) {
        null, OfflineState.REMOVING -> stringResource(R.string.player_download_label)
        OfflineState.QUEUED, OfflineState.DOWNLOADING ->
            stringResource(R.string.player_download_progress, ((download?.progress ?: 0f) * 100).toInt())
        OfflineState.PAUSED -> stringResource(R.string.player_download_resume_label)
        OfflineState.FAILED -> stringResource(R.string.player_download_retry_label)
        OfflineState.COMPLETED -> stringResource(R.string.player_downloaded)
    }
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = {
            when (state) {
                null, OfflineState.REMOVING -> Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )

                OfflineState.QUEUED, OfflineState.DOWNLOADING -> {
                    val progress = download?.progress ?: 0f
                    if (progress > 0f) {
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    }
                }

                OfflineState.PAUSED -> Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )

                OfflineState.FAILED -> Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )

                OfflineState.COMPLETED -> Icon(
                    imageVector = Icons.Filled.DownloadDone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
    )
}
