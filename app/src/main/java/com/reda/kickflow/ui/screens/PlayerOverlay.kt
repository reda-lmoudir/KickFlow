package com.reda.kickflow.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.reda.kickflow.R
import com.reda.kickflow.player.PlaybackPosition
import com.reda.kickflow.player.PlayerState
import com.reda.kickflow.player.VideoQuality
import com.reda.kickflow.ui.formatDurationSec
import com.reda.kickflow.ui.formatViewerCount
import com.reda.kickflow.ui.theme.KickGreen
import com.reda.kickflow.ui.theme.LiveRed

// Which controls a video gets, decided by kind only — never by the player
// position. Live streams have no timeline: no seek bar, no time labels, no
// ±10s buttons; they show the LIVE badge and viewer count instead.
data class VideoOverlayConfig(
    val showSeekControls: Boolean,
    val showLiveBadge: Boolean,
)

fun overlayConfigFor(isLive: Boolean): VideoOverlayConfig = VideoOverlayConfig(
    showSeekControls = !isLive,
    showLiveBadge = isLive,
)

const val SKIP_MS = 10_000L

// Position as a fraction of the duration, in double precision: at 0:03 of
// 7:45:09 the fraction is 0.0001, never 1.
fun seekFraction(positionMs: Long, durationMs: Long): Float {
    if (durationMs <= 0) return 0f
    return (positionMs.toDouble() / durationMs.toDouble()).coerceIn(0.0, 1.0).toFloat()
}

// Timeline after OpenKick's PlayerTimeline: a stock Material3 Slider with a
// custom track (played in Kick green, buffered in lighter white, remaining
// in faint white) and a round thumb. The old hand-rolled gesture loop is
// gone: the Slider owns the pointer handling, which is what OpenKick ships.
// While the user drags, the thumb follows the finger instead of fighting the
// player's position updates.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerTimeline(
    progress: Float,
    bufferedProgress: Float,
    positionMs: Long,
    durationMs: Long,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    status: @Composable (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val isDragging by interactionSource.collectIsDraggedAsState()
    var dragValue by remember { mutableStateOf<Float?>(null) }
    if (!isDragging && dragValue != null) dragValue = null
    val value = (dragValue ?: progress).coerceIn(0f, 1f)
    val targetHeight = 18.dp
    Column(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                status?.invoke()
                Text(
                    text = buildAnnotatedString {
                        if (status != null) append(" · ")
                        append(formatDurationSec(positionMs / 1_000))
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.72f))) {
                            append(" / ")
                            append(formatDurationSec(durationMs / 1_000))
                        }
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            actions()
        }
        if (enabled) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                Slider(
                    value = value,
                    onValueChange = { fraction ->
                        dragValue = fraction
                        onSeek(fraction)
                    },
                    onValueChangeFinished = { dragValue = null },
                    modifier = Modifier.fillMaxWidth().height(targetHeight),
                    interactionSource = interactionSource,
                    thumb = {
                        Box(
                            modifier = Modifier.size(width = 12.dp, height = targetHeight),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                Modifier
                                    .padding(bottom = if (isDragging) 0.dp else 1.dp)
                                    .size(if (isDragging) 12.dp else 10.dp)
                                    .background(KickGreen, CircleShape),
                            )
                        }
                    },
                    track = {
                        Canvas(Modifier.fillMaxWidth().height(targetHeight)) {
                            val thickness = 3.dp.toPx()
                            val radius = CornerRadius(thickness / 2)
                            val top = size.height - 6.dp.toPx() - radius.y
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.28f),
                                topLeft = Offset(0f, top),
                                size = Size(size.width, thickness),
                                cornerRadius = radius,
                            )
                            val bufferedWidth = size.width * bufferedProgress.coerceIn(0f, 1f)
                            if (bufferedWidth > 0f) {
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.55f),
                                    topLeft = Offset(0f, top),
                                    size = Size(bufferedWidth, thickness),
                                    cornerRadius = radius,
                                )
                            }
                            val playedWidth = size.width * value.coerceIn(0f, 1f)
                            if (playedWidth > 0f) {
                                drawRoundRect(
                                    color = KickGreen,
                                    topLeft = Offset(0f, top),
                                    size = Size(playedWidth, thickness),
                                    cornerRadius = radius,
                                )
                            }
                        }
                    },
                )
            }
        }
    }
}

// Overlay after OpenKick's CustomPlayerControls: gradient scrims top and
// bottom, top row (minimize, title, chat toggle in fullscreen, settings),
// big center play/pause (or a spinner while buffering), and the timeline
// plus the bottom row. Shown on tap, hidden a few seconds after playback
// resumes.
@Composable
fun VideoOverlay(
    ready: PlayerState.Ready,
    position: PlaybackPosition,
    showTitle: Boolean,
    isFullscreen: Boolean,
    showSeekSlider: Boolean,
    qualityMenuOpen: Boolean,
    onQualityMenuOpenChange: (Boolean) -> Unit,
    onTogglePlay: () -> Unit,
    onSkip: (Long) -> Unit,
    onToggleMute: () -> Unit,
    onSelectQuality: (VideoQuality) -> Unit,
    onToggleFullscreen: () -> Unit,
    onSeek: (Long) -> Unit,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier,
    seekInteractions: MutableInteractionSource = remember { MutableInteractionSource() },
    showChatToggle: Boolean = false,
    onToggleChat: () -> Unit = {},
) {
    val config = overlayConfigFor(ready.item.isLive)
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(0.35f)
                .background(OverlayTopScrim),
        )
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.4f)
                .background(OverlayBottomScrim),
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onMinimize) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.player_minimize),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            if (showTitle) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ready.item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = ready.item.streamerName,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            if (showChatToggle) {
                IconButton(onClick = onToggleChat) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Message,
                        contentDescription = stringResource(R.string.player_toggle_chat),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            IconButton(onClick = { onQualityMenuOpenChange(true) }) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.player_settings),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        if (ready.isBuffering) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (config.showSeekControls) {
                    IconButton(
                        onClick = { onSkip(-SKIP_MS) },
                        modifier = Modifier.size(56.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Replay10,
                            contentDescription = stringResource(R.string.player_skip_back),
                            tint = Color.White,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier
                        .size(50.dp)
                        .background(Color.Black.copy(alpha = 0.45f), shape = CircleShape),
                ) {
                    Icon(
                        imageVector = if (ready.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (ready.isPlaying) R.string.player_pause else R.string.player_play,
                        ),
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
                if (config.showSeekControls) {
                    IconButton(
                        onClick = { onSkip(SKIP_MS) },
                        modifier = Modifier.size(56.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Forward10,
                            contentDescription = stringResource(R.string.player_skip_forward),
                            tint = Color.White,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            if (showSeekSlider && config.showSeekControls && position.durationMs > 0) {
                PlayerTimeline(
                    progress = seekFraction(position.positionMs, position.durationMs),
                    bufferedProgress = seekFraction(position.bufferedMs, position.durationMs),
                    positionMs = position.positionMs,
                    durationMs = position.durationMs,
                    onSeek = { fraction -> onSeek((fraction * position.durationMs).toLong()) },
                    interactionSource = seekInteractions,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (config.showLiveBadge) {
                    Text(
                        text = stringResource(R.string.live_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier
                            .background(LiveRed, shape = MaterialTheme.shapes.small)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                    if (ready.item.viewerCount > 0) {
                        Text(
                            text = formatViewerCount(ready.item.viewerCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                if (config.showLiveBadge) {
                    Spacer(modifier = Modifier.weight(1f))
                }
                IconButton(onClick = onToggleMute) {
                    Icon(
                        imageVector = if (ready.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = stringResource(
                            if (ready.isMuted) R.string.player_unmute else R.string.player_mute,
                        ),
                        tint = Color.White,
                    )
                }
                QualityMenu(
                    ready = ready,
                    qualityMenuOpen = qualityMenuOpen,
                    onQualityMenuOpenChange = onQualityMenuOpenChange,
                    onSelectQuality = onSelectQuality,
                    dark = true,
                )
                IconButton(onClick = onToggleFullscreen) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = stringResource(
                            if (isFullscreen) R.string.player_exit_fullscreen else R.string.player_fullscreen,
                        ),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

private val OverlayTopScrim = Brush.verticalGradient(
    listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent),
)

private val OverlayBottomScrim = Brush.verticalGradient(
    listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)),
)

// The quality picker used inside the overlay: a text button that opens a
// dropdown with Auto, the real renditions, and Audio only.
@Composable
fun QualityMenu(
    ready: PlayerState.Ready,
    qualityMenuOpen: Boolean,
    onQualityMenuOpenChange: (Boolean) -> Unit,
    onSelectQuality: (VideoQuality) -> Unit,
    dark: Boolean,
) {
    val textColor = if (dark) Color.White else MaterialTheme.colorScheme.onSurface
    Box {
        TextButton(onClick = { onQualityMenuOpenChange(true) }) {
            Text(
                text = ready.selectedQuality?.label
                    ?: stringResource(R.string.player_quality_auto),
                color = textColor,
            )
        }
        DropdownMenu(
            expanded = qualityMenuOpen,
            onDismissRequest = { onQualityMenuOpenChange(false) },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.player_quality_auto)) },
                onClick = {
                    onSelectQuality(VideoQuality.Auto)
                    onQualityMenuOpenChange(false)
                },
            )
            for (quality in ready.qualities) {
                DropdownMenuItem(
                    text = { Text(quality.label) },
                    onClick = {
                        onSelectQuality(quality)
                        onQualityMenuOpenChange(false)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.player_audio_only)) },
                onClick = {
                    onSelectQuality(VideoQuality.AudioOnly)
                    onQualityMenuOpenChange(false)
                },
            )
        }
    }
}
