package com.reda.kickflow.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessMedium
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt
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
import com.reda.kickflow.player.videoAspectRatio
import com.reda.kickflow.ui.components.ChatPanel
import com.reda.kickflow.ui.formatViewerCount
import com.reda.kickflow.ui.theme.KickGreen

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
    onChannelClick: (String) -> Unit = {},
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val loadState by viewModel.loadState.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val chatOffline by viewModel.chatOffline.collectAsStateWithLifecycle()
    val pinnedMessages by viewModel.pinnedMessages.collectAsStateWithLifecycle()
    val isSaved by viewModel.isSaved.collectAsStateWithLifecycle()
    val offlineStatus by viewModel.offlineStatus.collectAsStateWithLifecycle()
    val liveStats by viewModel.liveStats.collectAsStateWithLifecycle()
    val downloadDialog by viewModel.downloadDialog.collectAsStateWithLifecycle()
    val isFollowed by viewModel.isFollowed.collectAsStateWithLifecycle()
    val playerManager = viewModel.playerManager
    val playbackSpeed by playerManager.playbackSpeed.collectAsStateWithLifecycle()
    val playerState by playerManager.state.collectAsStateWithLifecycle()
    val position by playerManager.position.collectAsStateWithLifecycle()
    // Real size of the decoded video: the video box follows it instead of a
    // fixed 16:9, so portrait video is not squeezed.
    val videoSize by playerManager.videoSize.collectAsStateWithLifecycle()
    val videoRatio = videoAspectRatio(videoSize.width, videoSize.height)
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
    var speedMenuOpen by remember { mutableStateOf(false) }
    // Fullscreen only: letterboxed / cropped to fill / stretched.
    var fit by rememberSaveable { mutableStateOf(VideoFit.FIT) }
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

    // A brightness set by swiping on the video belongs to this screen only.
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { window ->
                val params = window.attributes
                params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = params
            }
        }
    }

    BackHandler(enabled = isFullscreen) { isFullscreen = false }

    // Overlay controls hide a few seconds after playback resumes (and stay
    // put while paused, while dragging the timeline, or while the quality
    // menu is open).
    val isPlaying = (playerState as? PlayerState.Ready)?.isPlaying == true
    LaunchedEffect(isPlaying, controlsVisible, qualityMenuOpen, speedMenuOpen, draggingSeek) {
        if (isPlaying && controlsVisible && !qualityMenuOpen && !speedMenuOpen && !draggingSeek) {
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
                                fit = fit,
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
                                    speed = playbackSpeed,
                                    onSelectSpeed = { playerManager.setPlaybackSpeed(it) },
                                    speedMenuOpen = speedMenuOpen,
                                    onSpeedMenuOpenChange = { speedMenuOpen = it },
                                    behindLive = isBehindLive(position.behindLiveMs),
                                    onGoLive = { playerManager.seekToLiveEdge() },
                                    fit = fit,
                                    onCycleFit = { fit = fit.next() },
                                )
                            }
                            if (!controlsVisible && !ready.item.isLive && position.durationMs > 0) {
                                // Controls hidden: keep the playback position
                                // visible as a thin green line on the video's
                                // bottom edge.
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth(
                                            seekFraction(
                                                position.positionMs,
                                                position.durationMs,
                                            ),
                                        )
                                        .height(3.dp)
                                        .background(KickGreen),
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
                        isOfflineChat = chatOffline,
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
                            .aspectRatio(videoRatio)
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
                                showSeekSlider = true,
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
                                speed = playbackSpeed,
                                onSelectSpeed = { playerManager.setPlaybackSpeed(it) },
                                speedMenuOpen = speedMenuOpen,
                                onSpeedMenuOpenChange = { speedMenuOpen = it },
                                behindLive = isBehindLive(position.behindLiveMs),
                                onGoLive = { playerManager.seekToLiveEdge() },
                            )
                        }
                        if (!controlsVisible && !ready.item.isLive && position.durationMs > 0) {
                            // Controls hidden: keep the playback position
                            // visible as a thin green line on the video's
                            // bottom edge.
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth(
                                        seekFraction(
                                            position.positionMs,
                                            position.durationMs,
                                        ),
                                    )
                                    .height(3.dp)
                                    .background(KickGreen),
                            )
                        }
                    }
                    VideoInfoPanel(
                        item = ready.item,
                        liveStats = liveStats,
                        isFollowed = isFollowed,
                        onToggleFollow = { viewModel.toggleFollow() },
                        isSaved = isSaved,
                        onToggleSaved = { viewModel.toggleSaved() },
                        download = offlineStatus,
                        onDownloadClick = onDownloadClick,
                        onChannelClick = { onChannelClick(ready.item.slug) },
                    )
                }
            }
        }
        ChatPanel(
            chatState = chatState,
            isReplay = ready?.item?.isLive == false,
            isOfflineChat = chatOffline,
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
private const val HOLD_SPEED = 2f

private enum class LevelKind { BRIGHTNESS, VOLUME }

private data class LevelFeedback(val kind: LevelKind, val fraction: Float)

private data class SkipFeedback(val forward: Boolean, val id: Int)

private fun currentBrightness(activity: Activity?): Float {
    val window = activity?.window ?: return 0.5f
    val set = window.attributes.screenBrightness
    if (set >= 0f) return set
    return runCatching {
        Settings.System.getInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
    }.getOrDefault(0.5f)
}

private fun applyBrightness(activity: Activity?, fraction: Float) {
    val window = activity?.window ?: return
    val params = window.attributes
    params.screenBrightness = fraction.coerceIn(0.02f, 1f)
    window.attributes = params
}

// The video with its gestures: tap shows/hides the controls; double tap skips
// 10s (recordings); swiping up/down on the left half changes the brightness,
// on the right half the volume. Each gives a short on-screen confirmation.
@Composable
private fun VideoArea(
    playerManager: PlayerManager,
    ready: PlayerState.Ready,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
    modifier: Modifier = Modifier,
    fit: VideoFit = VideoFit.FIT,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audio = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    var videoSize by remember { mutableStateOf(IntSize.Zero) }
    var skip by remember { mutableStateOf<SkipFeedback?>(null) }
    var level by remember { mutableStateOf<LevelFeedback?>(null) }
    // Holding a finger on a recording plays it at 2x until released.
    var holdingFast by remember { mutableStateOf(false) }
    var speedBeforeHold by remember { mutableStateOf(1f) }

    // The confirmations fade after a moment; a new one restarts the wait.
    LaunchedEffect(skip) {
        if (skip != null) {
            kotlinx.coroutines.delay(650)
            skip = null
        }
    }
    LaunchedEffect(level) {
        if (level != null) {
            kotlinx.coroutines.delay(900)
            level = null
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { videoSize = it }
            .pointerInput(ready.item.isLive) {
                detectTapGestures(
                    onPress = {
                        tryAwaitRelease()
                        if (holdingFast) {
                            playerManager.setPlaybackSpeed(speedBeforeHold)
                            holdingFast = false
                        }
                    },
                    onLongPress = {
                        if (!ready.item.isLive && !holdingFast) {
                            speedBeforeHold = playerManager.playbackSpeed.value
                            playerManager.setPlaybackSpeed(HOLD_SPEED)
                            holdingFast = true
                        }
                    },
                    onTap = { onToggleControls() },
                    onDoubleTap = { offset ->
                        if (!ready.item.isLive && videoSize.width > 0) {
                            val forward = offset.x >= videoSize.width / 2
                            playerManager.seekBy(if (forward) SKIP_MS else -SKIP_MS)
                            skip = SkipFeedback(forward, (skip?.id ?: 0) + 1)
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                var kind = LevelKind.BRIGHTNESS
                var startFraction = 0f
                var travelled = 0f
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        kind = if (offset.x < size.width / 2f) LevelKind.BRIGHTNESS else LevelKind.VOLUME
                        travelled = 0f
                        startFraction = when (kind) {
                            LevelKind.BRIGHTNESS -> currentBrightness(activity)
                            LevelKind.VOLUME -> audio?.let {
                                val max = it.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                it.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
                            } ?: 0.5f
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        // A full-height swipe moves the level by about 1.5x.
                        travelled += -dragAmount / size.height.coerceAtLeast(1) * 1.5f
                        val fraction = (startFraction + travelled).coerceIn(0f, 1f)
                        when (kind) {
                            LevelKind.BRIGHTNESS -> applyBrightness(activity, fraction)
                            LevelKind.VOLUME -> audio?.let {
                                val max = it.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                it.setStreamVolume(
                                    AudioManager.STREAM_MUSIC,
                                    (fraction * max).roundToInt(),
                                    0,
                                )
                            }
                        }
                        level = LevelFeedback(kind, fraction)
                    },
                )
            },
    ) {
        VideoSurface(playerManager = playerManager, fit = fit)
        if (holdingFast) {
            Text(
                text = stringResource(R.string.player_hold_speed),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        skip?.let { feedback ->
            Text(
                text = if (feedback.forward) "+10s" else "-10s",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .align(if (feedback.forward) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 32.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            )
        }
        level?.let { feedback ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = if (feedback.kind == LevelKind.BRIGHTNESS) {
                        Icons.Filled.BrightnessMedium
                    } else {
                        Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = stringResource(
                        if (feedback.kind == LevelKind.BRIGHTNESS) {
                            R.string.player_brightness
                        } else {
                            R.string.player_volume
                        },
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${(feedback.fraction * 100).roundToInt()}%",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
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
private fun VideoSurface(playerManager: PlayerManager, fit: VideoFit = VideoFit.FIT) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                keepScreenOn = true
                resizeMode = fit.resizeMode
                playerManager.attachPlayerView(this)
            }
        },
        update = { view ->
            playerManager.attachPlayerView(view)
            view.resizeMode = fit.resizeMode
        },
        onRelease = { view -> playerManager.detachPlayerView(view) },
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
