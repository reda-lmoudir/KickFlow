package com.reda.kickflow.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.reda.kickflow.R
import com.reda.kickflow.offline.OfflineDownload
import com.reda.kickflow.offline.OfflineState
import com.reda.kickflow.player.PlayerManager
import com.reda.kickflow.player.PlayerState
import com.reda.kickflow.ui.components.ChatPanel
import com.reda.kickflow.ui.formatViewerCount

// Player page after OpenKick's RecordedPlayerScreen: video at the top (16:9)
// with overlay controls on it (tap to show, auto-hide while playing), a
// Slider timeline under the video for recordings, then title, streamer row
// with Follow, and chat filling the rest of the screen. Live streams get no
// timeline at all — the overlay shows the LIVE badge and viewer count
// instead. In fullscreen the chat opens as a side panel (35% width), like
// OpenKick's live player; it starts hidden and opens from the chat button.
@Composable
fun PlayerScreen(
    onMinimize: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val loadState by viewModel.loadState.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val pinnedMessages by viewModel.pinnedMessages.collectAsStateWithLifecycle()
    val isSaved by viewModel.isSaved.collectAsStateWithLifecycle()
    val offlineStatus by viewModel.offlineStatus.collectAsStateWithLifecycle()
    val downloadDialog by viewModel.downloadDialog.collectAsStateWithLifecycle()
    val isFollowed by viewModel.isFollowed.collectAsStateWithLifecycle()
    val playerManager = viewModel.playerManager
    val playerState by playerManager.state.collectAsStateWithLifecycle()
    val position by playerManager.position.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    // Android 13+: the download progress notification needs this permission.
    // Asked once, before the first download of this video; denying it only
    // hides the notification.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {}
    val onDownloadClick = {
        if (offlineStatus == null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.onDownloadClick()
    }
    DownloadDialog(
        state = downloadDialog,
        onSelect = { viewModel.confirmDownload(it) },
        onDismiss = { viewModel.dismissDownloadDialog() },
    )
    val isInPip = activity?.isInPictureInPictureMode == true

    var isFullscreen by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var qualityMenuOpen by remember { mutableStateOf(false) }
    var isFullscreenChatOpen by remember { mutableStateOf(false) }
    val seekInteractions = remember { MutableInteractionSource() }
    val draggingSeek by seekInteractions.collectIsDraggedAsState()

    // The player screen is open: leaving the app should enter PiP, not stop
    // playback. Position polling runs only while this screen is composed —
    // a loop that outlives the screen was one of the paths that could kill
    // the app on its own.
    DisposableEffect(playerManager) {
        playerManager.isPlayerScreenOpen = true
        playerManager.startPositionPolling()
        onDispose {
            playerManager.stopPositionPolling()
            playerManager.isPlayerScreenOpen = false
        }
    }

    // Fullscreen rotates the screen and hides the system bars; leaving the
    // screen (or exiting fullscreen) restores both.
    DisposableEffect(activity, isFullscreen) {
        if (activity == null) return@DisposableEffect onDispose {}
        val window = activity.window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (isFullscreen) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler(enabled = isFullscreen) { isFullscreen = false }

    // Overlay controls hide a few seconds after playback resumes (and stay
    // put while paused, while dragging the timeline, or while the quality
    // menu is open).
    val isPlaying = (playerState as? PlayerState.Ready)?.isPlaying == true
    LaunchedEffect(isPlaying, controlsVisible, qualityMenuOpen, draggingSeek) {
        if (isPlaying && controlsVisible && !qualityMenuOpen && !draggingSeek) {
            kotlinx.coroutines.delay(3_000)
            controlsVisible = false
        }
    }

    val ready = playerState as? PlayerState.Ready

    // The video comes first: the chat body stays empty until the player has
    // been ready once, and does not go away again on a later rebuffer.
    var chatRevealed by remember { mutableStateOf(ready != null) }
    LaunchedEffect(ready != null) { if (ready != null) chatRevealed = true }

    // Picture-in-picture shows only the video.
    if (isInPip) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            VideoSurface(playerManager = playerManager)
        }
        return
    }

    if (isFullscreen) {
        val error = playerState as? PlayerState.Error
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when (loadState) {
                    PlayerLoadState.Loading -> CenteredSpinner()
                    is PlayerLoadState.Error -> PlayerError(
                        message = (loadState as PlayerLoadState.Error).message,
                        onRetry = { viewModel.retry() },
                    )

                    PlayerLoadState.Ready -> {
                        if (error != null) {
                            PlayerError(message = error.message, onRetry = { viewModel.retry() })
                        } else if (ready == null) {
                            CenteredSpinner()
                        } else {
                            VideoArea(
                                playerManager = playerManager,
                                ready = ready,
                                controlsVisible = controlsVisible,
                                onToggleControls = { controlsVisible = !controlsVisible },
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (ready.isBuffering && !controlsVisible) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
                            if (controlsVisible) {
                                VideoOverlay(
                                    ready = ready,
                                    position = position,
                                    showTitle = true,
                                    isFullscreen = true,
                                    showSeekSlider = true,
                                    qualityMenuOpen = qualityMenuOpen,
                                    onQualityMenuOpenChange = { qualityMenuOpen = it },
                                    onTogglePlay = { playerManager.togglePlay() },
                                    onSkip = { playerManager.seekBy(it) },
                                    onToggleMute = { playerManager.setMuted(!ready.isMuted) },
                                    onSelectQuality = { playerManager.setQuality(it) },
                                    onToggleFullscreen = { isFullscreen = false },
                                    onSeek = { playerManager.seekTo(it) },
                                    onMinimize = onMinimize,
                                    seekInteractions = seekInteractions,
                                    showChatToggle = true,
                                    onToggleChat = { isFullscreenChatOpen = !isFullscreenChatOpen },
                                )
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = isFullscreenChatOpen,
                enter = expandHorizontally(expandFrom = Alignment.Start),
                exit = shrinkHorizontally(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.35f)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                if (dragAmount > 50) {
                                    isFullscreenChatOpen = false
                                    change.consume()
                                }
                            }
                        },
                ) {
                    ChatPanel(
                        chatState = chatState,
                        isReplay = ready?.item?.isLive == false,
                        onRetryChat = { viewModel.retryChat() },
                        pinned = pinnedMessages,
                        onPinMessage = { viewModel.pinMessage(it) },
                        onUnpinMessage = { viewModel.unpinMessage(it) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when (loadState) {
            PlayerLoadState.Loading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Color.White)
            }

            is PlayerLoadState.Error -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                PlayerError(
                    message = (loadState as PlayerLoadState.Error).message,
                    onRetry = { viewModel.retry() },
                )
            }

            PlayerLoadState.Ready -> {
                val error = playerState as? PlayerState.Error
                if (error != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        PlayerError(message = error.message, onRetry = { viewModel.retry() })
                    }
                } else if (ready == null) {
                    // play() has been called but the player has no tracks yet:
                    // hold the video's place so the chat never takes the top.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = Color.White)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black),
                    ) {
                        VideoArea(
                            playerManager = playerManager,
                            ready = ready,
                            controlsVisible = controlsVisible,
                            onToggleControls = { controlsVisible = !controlsVisible },
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (ready.isBuffering && !controlsVisible) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                        if (controlsVisible) {
                            VideoOverlay(
                                ready = ready,
                                position = position,
                                showTitle = false,
                                isFullscreen = false,
                                showSeekSlider = false,
                                qualityMenuOpen = qualityMenuOpen,
                                onQualityMenuOpenChange = { qualityMenuOpen = it },
                                onTogglePlay = { playerManager.togglePlay() },
                                onSkip = { playerManager.seekBy(it) },
                                onToggleMute = { playerManager.setMuted(!ready.isMuted) },
                                onSelectQuality = { playerManager.setQuality(it) },
                                onToggleFullscreen = { isFullscreen = true },
                                onSeek = { playerManager.seekTo(it) },
                                onMinimize = onMinimize,
                                seekInteractions = seekInteractions,
                            )
                        }
                    }
                    if (!ready.item.isLive && position.durationMs > 0) {
                        PlayerTimeline(
                            progress = seekFraction(position.positionMs, position.durationMs),
                            bufferedProgress = seekFraction(position.bufferedMs, position.durationMs),
                            positionMs = position.positionMs,
                            durationMs = position.durationMs,
                            onSeek = { fraction -> playerManager.seekTo((fraction * position.durationMs).toLong()) },
                            interactionSource = seekInteractions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                        )
                    }
                    StreamerRow(
                        ready = ready,
                        isFollowed = isFollowed,
                        onToggleFollow = { viewModel.toggleFollow() },
                        isSaved = isSaved,
                        onToggleSaved = { viewModel.toggleSaved() },
                        download = offlineStatus,
                        onDownloadClick = onDownloadClick,
                    )
                }
            }
        }
        ChatPanel(
            chatState = chatState,
            isReplay = ready?.item?.isLive == false,
            onRetryChat = { viewModel.retryChat() },
            hold = !chatRevealed,
            pinned = pinnedMessages,
            onPinMessage = { viewModel.pinMessage(it) },
            onUnpinMessage = { viewModel.unpinMessage(it) },
            modifier = Modifier.weight(1f),
        )
    }
}

// The video surface with tap and double-tap gestures, after OpenKick's
// PlayerGestureArea: a single tap toggles the controls; a double tap on the
// left/right half skips ∓10s (recordings only).
@Composable
private fun VideoArea(
    playerManager: PlayerManager,
    ready: PlayerState.Ready,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var videoWidthPx by remember { mutableIntStateOf(0) }
    Box(
        modifier = modifier
            .onSizeChanged { videoWidthPx = it.width }
            .pointerInput(ready.item.isLive) {
                detectTapGestures(
                    onTap = { onToggleControls() },
                    onDoubleTap = { offset ->
                        if (!ready.item.isLive && videoWidthPx > 0) {
                            playerManager.seekBy(
                                if (offset.x < videoWidthPx / 2) -SKIP_MS else SKIP_MS,
                            )
                        }
                    },
                )
            },
    ) {
        VideoSurface(playerManager = playerManager)
    }
}

@Composable
private fun StreamerRow(
    ready: PlayerState.Ready,
    isFollowed: Boolean,
    onToggleFollow: () -> Unit,
    isSaved: Boolean = false,
    onToggleSaved: () -> Unit = {},
    download: OfflineDownload? = null,
    onDownloadClick: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val avatarUrl = ready.item.streamerAvatarUrl
        if (avatarUrl != null) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = null,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ready.item.streamerName.firstOrNull()?.toString().orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ready.item.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (ready.item.isLive && ready.item.viewerCount > 0) {
                    stringResource(
                        R.string.player_streamer_live,
                        ready.item.streamerName,
                        formatViewerCount(ready.item.viewerCount),
                    )
                } else {
                    ready.item.streamerName
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Recordings (VOD / clip) can be downloaded for offline viewing.
        if (!ready.item.isLive) {
            DownloadButton(download = download, onClick = onDownloadClick)
        }
        // ...and saved to the Library.
        if (!ready.item.isLive) {
            IconButton(onClick = onToggleSaved) {
                Icon(
                    imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = stringResource(
                        if (isSaved) R.string.player_unsave else R.string.player_save,
                    ),
                    tint = if (isSaved) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (ready.item.channelSlug != null) {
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

// The download button: start, progress ring (tap to pause), resume, retry, done.
@Composable
private fun DownloadButton(download: OfflineDownload?, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    IconButton(onClick = onClick) {
        when (download?.state) {
            null, OfflineState.REMOVING -> Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = stringResource(R.string.player_download),
                tint = muted,
            )

            OfflineState.QUEUED, OfflineState.DOWNLOADING -> {
                val description = stringResource(R.string.player_download_pause)
                val ring = Modifier
                    .size(22.dp)
                    .semantics { contentDescription = description }
                val progress = download?.progress ?: 0f
                if (progress > 0f) {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = ring,
                        strokeWidth = 2.dp,
                    )
                } else {
                    CircularProgressIndicator(modifier = ring, strokeWidth = 2.dp)
                }
            }

            OfflineState.PAUSED -> Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = stringResource(R.string.player_download_resume),
                tint = primary,
            )

            OfflineState.FAILED -> Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = stringResource(R.string.player_download_retry),
                tint = MaterialTheme.colorScheme.error,
            )

            OfflineState.COMPLETED -> Icon(
                imageVector = Icons.Filled.DownloadDone,
                contentDescription = stringResource(R.string.player_downloaded),
                tint = primary,
            )
        }
    }
}

@Composable
private fun CenteredSpinner() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = Color.White)
    }
}

@Composable
private fun VideoSurface(playerManager: PlayerManager) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                keepScreenOn = true
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                player = playerManager.player
            }
        },
        update = { view -> view.player = playerManager.player },
        onRelease = { view -> view.player = null },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun PlayerError(message: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.player_error_title),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.7f),
            )
            Spacer(modifier = Modifier.height(16.dp))
            androidx.compose.material3.Button(onClick = onRetry) {
                Text(text = stringResource(R.string.retry))
            }
        }
    }
}
