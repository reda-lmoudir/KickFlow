package com.reda.kickflow.ui.screens

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.reda.kickflow.R
import com.reda.kickflow.data.local.LibraryItemEntity
import com.reda.kickflow.offline.OfflineChatStatus
import com.reda.kickflow.offline.OfflineDownload
import com.reda.kickflow.offline.OfflineState
import com.reda.kickflow.player.PlaybackKind
import com.reda.kickflow.ui.EmptyState
import com.reda.kickflow.ui.formatDurationMs
import com.reda.kickflow.ui.formatFileSize
import com.reda.kickflow.ui.theme.LiveRed

private enum class LibraryTab(@StringRes val titleRes: Int) {
    Downloads(R.string.library_tab_downloads),
    History(R.string.library_tab_history),
    Saved(R.string.library_tab_saved),
}

// One action of a row's overflow menu.
private data class RowAction(val label: String, val onClick: () -> Unit)

@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
    onItemClick: (LibraryItemEntity) -> Unit = {},
    onOfflineClick: (String) -> Unit = {},
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val chatStates by viewModel.chatStates.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = LibraryTab.entries

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, tab ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(stringResource(tab.titleRes)) },
                )
            }
        }
        when (tabs[selectedTab]) {
            LibraryTab.Downloads -> DownloadsTab(
                downloads = downloads,
                chatStates = chatStates,
                onPlay = onOfflineClick,
                onPause = viewModel::pauseDownload,
                onResume = viewModel::resumeDownload,
                onRetry = viewModel::retryDownload,
                onDelete = viewModel::deleteDownload,
                onDownloadChat = viewModel::downloadChat,
            )

            LibraryTab.History -> HistoryTab(
                history = history,
                savedIds = remember(saved) { saved.orEmpty().mapTo(HashSet()) { it.id } },
                onClick = onItemClick,
                onRemove = viewModel::removeFromHistory,
                onToggleSaved = viewModel::toggleSaved,
                onClear = viewModel::clearHistory,
            )

            LibraryTab.Saved -> SavedTab(
                saved = saved,
                onClick = onItemClick,
                onRemove = viewModel::toggleSaved,
            )
        }
    }
}

@Composable
private fun LibraryLoading() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

// ---------------------------------------------------------------- Downloads

@Composable
private fun DownloadsTab(
    downloads: List<OfflineDownload>?,
    chatStates: Map<Long, OfflineChatStatus>,
    onPlay: (String) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDownloadChat: (OfflineDownload) -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<OfflineDownload?>(null) }
    when {
        downloads == null -> LibraryLoading()
        downloads.isEmpty() -> EmptyState(
            icon = Icons.Filled.CloudDownload,
            title = stringResource(R.string.library_downloads_empty_title),
            message = stringResource(R.string.library_downloads_empty_message),
        )

        else -> Column(modifier = Modifier.fillMaxSize()) {
            val usedBytes = downloads.sumOf { it.bytesDownloaded }
            Text(
                text = stringResource(
                    R.string.library_downloads_summary,
                    downloads.size,
                    formatFileSize(usedBytes),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyColumn(
                contentPadding = PaddingValues(bottom = 8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(downloads, key = { it.id }) { download ->
                    DownloadRow(
                        download = download,
                        chatStatus = download.meta.videoId?.let { chatStates[it] },
                        onClick = {
                            if (download.state == OfflineState.COMPLETED) onPlay(download.id)
                        },
                        onPause = { onPause(download.id) },
                        onResume = { onResume(download.id) },
                        onRetry = { onRetry(download.id) },
                        onDelete = { pendingDelete = download },
                        onDownloadChat = { onDownloadChat(download) },
                    )
                }
            }
        }
    }
    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.library_delete_title)) },
            text = { Text(stringResource(R.string.library_delete_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(target.id)
                        pendingDelete = null
                    },
                ) { Text(stringResource(R.string.library_confirm_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.library_cancel))
                }
            },
        )
    }
}

@Composable
private fun DownloadRow(
    download: OfflineDownload,
    chatStatus: OfflineChatStatus?,
    onClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onDownloadChat: () -> Unit,
) {
    val meta = download.meta
    val percent = (download.progress * 100).toInt()
    val status = when (download.state) {
        OfflineState.COMPLETED -> stringResource(
            R.string.library_download_done,
            meta.qualityLabel,
            formatFileSize(download.bytesDownloaded),
        )
        OfflineState.DOWNLOADING -> stringResource(
            R.string.library_download_progress,
            percent,
            formatFileSize(download.bytesDownloaded),
        )
        OfflineState.PAUSED -> stringResource(R.string.library_download_paused, percent)
        OfflineState.QUEUED -> stringResource(R.string.library_download_queued)
        OfflineState.FAILED -> stringResource(R.string.library_download_failed)
        OfflineState.REMOVING -> stringResource(R.string.library_download_removing)
    }
    // Stored replay chat, when this VOD has any: its progress while it
    // downloads, "Chat saved" once it is complete.
    val chatDetail = when (chatStatus) {
        is OfflineChatStatus.Downloading -> stringResource(
            R.string.library_chat_downloading,
            (chatStatus.progress * 100).toInt(),
        )
        is OfflineChatStatus.Completed -> stringResource(R.string.library_chat_saved)
        else -> null
    }
    val detail = listOfNotNull(status, chatDetail).joinToString(" · ")
    val inProgress = download.state != OfflineState.COMPLETED && download.state != OfflineState.REMOVING
    MediaRow(
        thumbnailUrl = meta.thumbnailUrl,
        durationMs = meta.durationMs,
        liveBadge = false,
        progress = if (inProgress) download.progress else null,
        title = meta.title,
        subtitle = meta.streamerName,
        detail = detail,
        detailIsError = download.state == OfflineState.FAILED,
        onClick = onClick,
        quickAction = when (download.state) {
            OfflineState.DOWNLOADING, OfflineState.QUEUED ->
                QuickAction(Icons.Filled.Pause, stringResource(R.string.library_pause), onPause)
            OfflineState.PAUSED ->
                QuickAction(Icons.Filled.PlayArrow, stringResource(R.string.library_resume), onResume)
            OfflineState.FAILED ->
                QuickAction(Icons.Filled.Refresh, stringResource(R.string.library_retry), onRetry)
            else -> null
        },
        actions = buildList {
            // A finished VOD without stored chat can still get its chat:
            // downloaded later, for the videos saved before this feature.
            if (download.state == OfflineState.COMPLETED &&
                meta.kind == PlaybackKind.VOD.name &&
                meta.videoId != null &&
                chatStatus !is OfflineChatStatus.Completed &&
                chatStatus !is OfflineChatStatus.Downloading
            ) {
                add(RowAction(stringResource(R.string.library_download_chat), onDownloadChat))
            }
            add(RowAction(stringResource(R.string.library_delete_download), onDelete))
        },
    )
}

// ------------------------------------------------------------------ History

@Composable
private fun HistoryTab(
    history: List<LibraryItemEntity>?,
    savedIds: Set<String>,
    onClick: (LibraryItemEntity) -> Unit,
    onRemove: (String) -> Unit,
    onToggleSaved: (String) -> Unit,
    onClear: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    when {
        history == null -> LibraryLoading()
        history.isEmpty() -> EmptyState(
            icon = Icons.Filled.History,
            title = stringResource(R.string.library_history_empty_title),
            message = stringResource(R.string.library_history_empty_message),
        )

        else -> Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.library_clear_history))
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(bottom = 8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(history, key = { it.id }) { item ->
                    val isSaved = item.id in savedIds
                    val actions = buildList {
                        if (item.playbackKind != PlaybackKind.LIVE) {
                            add(
                                RowAction(
                                    stringResource(
                                        if (isSaved) R.string.library_unsave else R.string.library_save,
                                    ),
                                ) { onToggleSaved(item.id) },
                            )
                        }
                        add(
                            RowAction(stringResource(R.string.library_remove_history)) {
                                onRemove(item.id)
                            },
                        )
                    }
                    LibraryItemRow(
                        item = item,
                        timestampMs = item.lastWatchedAtEpochMs,
                        onClick = { onClick(item) },
                        actions = actions,
                    )
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.library_clear_history_title)) },
            text = { Text(stringResource(R.string.library_clear_history_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClear()
                        confirmClear = false
                    },
                ) { Text(stringResource(R.string.library_confirm_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.library_cancel))
                }
            },
        )
    }
}

// -------------------------------------------------------------------- Saved

@Composable
private fun SavedTab(
    saved: List<LibraryItemEntity>?,
    onClick: (LibraryItemEntity) -> Unit,
    onRemove: (String) -> Unit,
) {
    when {
        saved == null -> LibraryLoading()
        saved.isEmpty() -> EmptyState(
            icon = Icons.Filled.Bookmark,
            title = stringResource(R.string.library_saved_empty_title),
            message = stringResource(R.string.library_saved_empty_message),
        )

        else -> LazyColumn(
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(saved, key = { it.id }) { item ->
                LibraryItemRow(
                    item = item,
                    timestampMs = item.savedAtEpochMs ?: 0L,
                    onClick = { onClick(item) },
                    actions = listOf(
                        RowAction(stringResource(R.string.library_remove_saved)) { onRemove(item.id) },
                    ),
                )
            }
        }
    }
}

@Composable
private fun LibraryItemRow(
    item: LibraryItemEntity,
    timestampMs: Long,
    onClick: () -> Unit,
    actions: List<RowAction>,
) {
    val kind = stringResource(
        when (item.playbackKind) {
            PlaybackKind.LIVE -> R.string.library_kind_live
            PlaybackKind.VOD -> R.string.library_kind_vod
            PlaybackKind.CLIP -> R.string.library_kind_clip
        },
    )
    val whenText = remember(timestampMs) {
        if (timestampMs > 0) {
            DateUtils.getRelativeTimeSpanString(
                timestampMs,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS,
            ).toString()
        } else {
            ""
        }
    }
    val resume = if (item.positionMs > 0 && item.durationMs > 0) {
        (item.positionMs.toFloat() / item.durationMs).coerceIn(0f, 1f)
    } else {
        null
    }
    MediaRow(
        thumbnailUrl = item.thumbnailUrl,
        durationMs = if (item.playbackKind == PlaybackKind.LIVE) 0 else item.durationMs,
        liveBadge = item.playbackKind == PlaybackKind.LIVE,
        progress = resume,
        title = item.title.ifBlank { item.streamerName },
        subtitle = item.streamerName,
        detail = listOf(kind, whenText).filter { it.isNotBlank() }.joinToString(" · "),
        detailIsError = false,
        onClick = onClick,
        quickAction = null,
        actions = actions,
    )
}

// ------------------------------------------------------------------- Shared

private data class QuickAction(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: String,
    val onClick: () -> Unit,
)

// A library row: 16:9 thumbnail (duration or LIVE badge, progress bar), title,
// streamer, a detail line, an optional quick button and an overflow menu.
@Composable
private fun MediaRow(
    thumbnailUrl: String?,
    durationMs: Long,
    liveBadge: Boolean,
    progress: Float?,
    title: String,
    subtitle: String,
    detail: String,
    detailIsError: Boolean,
    onClick: () -> Unit,
    quickAction: QuickAction?,
    actions: List<RowAction>,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(144.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (liveBadge) {
                Text(
                    text = stringResource(R.string.live_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .background(LiveRed, RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            } else if (durationMs > 0) {
                Text(
                    text = formatDurationMs(durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
            if (progress != null && progress > 0f) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (detailIsError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (quickAction != null) {
            IconButton(onClick = quickAction.onClick) {
                Icon(imageVector = quickAction.icon, contentDescription = quickAction.label)
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.library_more),
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                actions.forEach { action ->
                    DropdownMenuItem(
                        text = { Text(action.label) },
                        onClick = {
                            menuOpen = false
                            action.onClick()
                        },
                    )
                }
            }
        }
    }
}
