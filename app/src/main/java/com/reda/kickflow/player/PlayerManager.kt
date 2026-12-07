package com.reda.kickflow.player

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import com.reda.kickflow.offline.OfflineStorage
import com.reda.kickflow.service.PlaybackService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineExceptionHandler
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

data class PlaybackPosition(
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val isSeekable: Boolean = false,
    // How far the player has buffered ahead; 0 when unknown.
    val bufferedMs: Long = 0,
    // Live only: wall-clock time (ms since epoch) of the frame on screen, from
    // the stream's program-date-time; 0 when the stream does not carry it.
    val frameEpochMs: Long = 0,
    // Live only: how far the playhead is behind the live edge (after a pause or
    // a long rebuffer); 0 when at the edge or not live.
    val behindLiveMs: Long = 0,
)

// Renditions from the player's tracks, highest first, de-duplicated by label.
// Auto and Audio-only are menu entries, not track options, so they are not
// listed here.
internal fun qualitiesFromTracks(tracks: Tracks): List<VideoQuality> {
    val qualities = mutableListOf<VideoQuality>()
    for (group in tracks.groups) {
        if (group.type != C.TRACK_TYPE_VIDEO) continue
        for (i in 0 until group.length) {
            val format = group.getTrackFormat(i)
            if (format.height <= 0) continue
            val label = qualityLabel(format.height, format.frameRate)
            if (qualities.none { it.label == label }) {
                qualities += VideoQuality(
                    label = label,
                    height = format.height,
                    isAuto = false,
                    trackGroup = group.mediaTrackGroup,
                    trackIndex = i,
                )
            }
        }
    }
    return qualities.sortedByDescending { it.height }
}

// Start the playback service only once playback is actually playing, and
// start it as a regular service (not a foreground service): a foreground
// service must call startForeground() within ~5s, and MediaSessionService
// only posts its notification once playback starts — starting it as a
// foreground service before that is what crashed the app with
// ForegroundServiceDidNotStartInTimeException. Started normally, there is
// no deadline; Media3 promotes the service to foreground itself when it
// posts the media notification.
internal fun shouldStartPlaybackService(isPlaying: Boolean, serviceStarted: Boolean): Boolean =
    isPlaying && !serviceStarted
@Singleton
class PlayerManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val offlineStorage: OfflineStorage,
) {
    // The ExoPlayer itself is NOT exposed: the screen and the service only
    // get it through the methods below. The screen attaches its PlayerView
    // (attach/detachPlayerView); the playback service builds its
    // MediaSession from playerForService(). Nothing in the UI layer calls
    // player methods directly.
    private var exoPlayer: ExoPlayer? = null
    private var selectedQuality: VideoQuality? = null
    private var isExplicitlyPausedByUser = false
    private var playbackServiceStarted = false

    private val _state = MutableStateFlow<PlayerState>(PlayerState.Idle)
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    // Current playback position, polled while the player screen is open (see
    // startPositionPolling). The seek bar and the VOD replay-chat window both
    // read this; live streams report isSeekable = false and no duration.
    private val _position = MutableStateFlow(PlaybackPosition())
    val position: StateFlow<PlaybackPosition> = _position.asStateFlow()

    // Playback speed of a recording (1 = normal); live streams always play at 1.
    private val _playbackSpeed = MutableStateFlow(1f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    // Size of the decoded video, from onVideoSizeChanged. The screen sizes
    // the video box from this (never a fixed 16:9), so portrait video is not
    // squeezed. UNKNOWN until the first frame reports its size.
    private val _videoSize = MutableStateFlow(VideoSize.UNKNOWN)
    val videoSize: StateFlow<VideoSize> = _videoSize.asStateFlow()

    // A failure in a background player task (e.g. an ExoPlayer getter
    // throwing) must never kill the app: log it and keep going.
    private val backgroundHandler = CoroutineExceptionHandler { _, error ->
        Log.e("PlayerManager", "Background player task failed", error)
    }
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + backgroundHandler,
    )
    private var positionJob: Job? = null

    // The screen hands its PlayerView to the manager; the manager owns the
    // player and decides which one the view shows. The view never reads the
    // player itself.
    fun attachPlayerView(view: PlayerView) {
        view.player = exoPlayer
    }

    fun detachPlayerView(view: PlayerView) {
        if (view.player === exoPlayer) view.player = null
    }

    // The URL being played (the stream's master playlist), for the
    // download dialog. The ViewModel asks for the URL; it never touches
    // the player itself.
    fun currentPlaybackUrl(): String? =
        exoPlayer?.currentMediaItem?.localConfiguration?.uri?.toString()

    // The playback service's MediaSession needs the player. Service-only:
    // the UI layer must use attachPlayerView instead.
    fun playerForService(): ExoPlayer = initializePlayer()

    val currentItem: PlayerItem?
        get() = when (val s = _state.value) {
            is PlayerState.Loading -> s.item
            is PlayerState.Ready -> s.item
            is PlayerState.Error -> s.item
            PlayerState.Idle -> null
        }

    // Set by the Player screen while it is composed; MainActivity uses it to
    // decide whether leaving the app should enter picture-in-picture.
    var isPlayerScreenOpen: Boolean = false

    private fun dispatch(event: PlayerEvent) {
        _state.value = PlayerStateMachine.reduce(_state.value, event)
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> dispatch(PlayerEvent.Buffering)
                Player.STATE_READY -> dispatch(PlayerEvent.PlaybackReady)
                Player.STATE_ENDED -> {
                    // A live stream ending is an error; a finished VOD/clip
                    // just parks at the end instead of showing an error.
                    if (currentItem?.isLive != false) {
                        dispatch(PlayerEvent.Failed("Stream ended"))
                    } else {
                        exoPlayer?.let { player ->
                            val duration = player.duration.takeIf { it > 0 } ?: 0L
                            player.seekTo(duration)
                            player.pause()
                        }
                        dispatch(PlayerEvent.Pause)
                    }
                }
                Player.STATE_IDLE -> Unit
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            dispatch(if (isPlaying) PlayerEvent.Play else PlayerEvent.Pause)
            if (shouldStartPlaybackService(isPlaying, playbackServiceStarted)) {
                startPlaybackService()
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _videoSize.value = videoSize
        }

        override fun onPlayerError(error: PlaybackException) {
            dispatch(PlayerEvent.Failed("Couldn't play this stream"))
        }

        override fun onTracksChanged(tracks: Tracks) {
            val qualities = qualitiesFromTracks(tracks)
            dispatch(PlayerEvent.TracksAvailable(qualities))
            reapplySelectedQuality(qualities)
        }
    }

    // Builds the player on first use (also called by PlaybackService when the
    // system starts it). The factory owns the construction; the manager only
    // keeps the instance and its listener.
    fun initializePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        val player = PlayerFactory.createPlayer(context, playerListener)
        exoPlayer = player
        return player
    }

    fun play(item: PlayerItem, playbackUrl: String) {
        if (currentItem?.slug == item.slug && _state.value is PlayerState.Ready) {
            exoPlayer?.play()
            return
        }
        isExplicitlyPausedByUser = false
        selectedQuality = null
        _videoSize.value = VideoSize.UNKNOWN
        val player = initializePlayer()
        // A new video starts at normal speed.
        player.setPlaybackSpeed(1f)
        _playbackSpeed.value = 1f
        dispatch(PlayerEvent.Start(item))
        val mediaItem = MediaItem.Builder().setUri(playbackUrl).setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(item.title.ifBlank { "KickFlow" })
                .setArtist(item.streamerName)
                .setArtworkUri(item.streamerAvatarUrl?.let { android.net.Uri.parse(it) })
                .build(),
        ).build()
        val source = if (item.isLive || playbackUrl.contains(".m3u8", ignoreCase = true)) {
            HlsMediaSource.Factory(buildDataSourceFactory(item.isLive)).createMediaSource(mediaItem)
        } else {
            ProgressiveMediaSource.Factory(buildDataSourceFactory(item.isLive)).createMediaSource(mediaItem)
        }
        player.setMediaSource(source, C.TIME_UNSET)
        player.prepare()
        if (!isExplicitlyPausedByUser) {
            player.playWhenReady = true
        }
    }

    // The service starts only once playback is actually playing (see
    // shouldStartPlaybackService), as a regular service: Media3 promotes it
    // to foreground when it posts the media notification. Starting it as a
    // foreground service can throw when the app is backgrounded (Android
    // 12+); a failure here must not crash playback, the service just won't
    // keep the app alive in the background.
    private fun startPlaybackService() {
        runCatching {
            context.startService(Intent(context, PlaybackService::class.java))
        }.onSuccess {
            playbackServiceStarted = true
        }.onFailure {
            Log.w("PlayerManager", "Could not start playback service", it)
        }
    }

    // The default data source factory is fine for Kick's HLS streams; kept as
    // a separate function so a custom factory can be injected later.
    // Recordings are read through the offline cache first, so a downloaded
    // video plays without the network; live streams never touch it. If the
    // cache cannot be opened, playback just streams.
    private fun buildDataSourceFactory(isLive: Boolean): DataSource.Factory =
        if (isLive) {
            androidx.media3.datasource.DefaultDataSource.Factory(context)
        } else {
            runCatching { offlineStorage.cacheDataSourceFactory() }
                .getOrElse { androidx.media3.datasource.DefaultDataSource.Factory(context) }
        }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val duration = player.duration.takeIf { it > 0 } ?: return
        player.seekTo(positionMs.coerceIn(0, duration))
    }

    // ±10s skip for recordings; live has no seeking, so this is a no-op there.
    fun seekBy(deltaMs: Long) {
        val player = exoPlayer ?: return
        if (currentItem?.isLive != false) return
        val duration = player.duration.takeIf { it > 0 } ?: return
        player.seekTo((player.currentPosition + deltaMs).coerceIn(0, duration))
    }

    fun seekToLiveEdge() {
        exoPlayer?.seekToDefaultPosition()
    }

    // Speed for recordings (the player keeps the pitch); a no-op for live.
    fun setPlaybackSpeed(speed: Float) {
        val player = exoPlayer ?: return
        if (currentItem?.isLive != false) return
        player.setPlaybackSpeed(speed)
        _playbackSpeed.value = speed
    }

    // Position polling runs only while the player screen is open (the screen
    // starts/stops it): a loop that outlives the screen was one of the paths
    // that could kill the app on its own. Ticks every 250ms, like OpenKick.
    fun startPositionPolling() {
        if (positionJob?.isActive == true) return
        positionJob = scope.launch {
            while (isActive) {
                // One bad read (e.g. an ExoPlayer getter throwing) skips a
                // tick instead of killing the polling loop and the app.
                runCatching {
                    val player = exoPlayer
                    if (player != null) {
                        val duration = player.duration.takeIf { it > 0 } ?: 0L
                        val seekable = currentItem?.isLive == false && duration > 0
                        _position.value = PlaybackPosition(
                            positionMs = player.currentPosition.coerceAtLeast(0),
                            durationMs = if (seekable) duration else 0L,
                            isSeekable = seekable,
                            bufferedMs = player.bufferedPosition
                                .takeIf { it > 0 } ?: 0L,
                            frameEpochMs = liveFrameEpochMs(player),
                            behindLiveMs = liveBehindMs(player),
                        )
                    }
                }.onFailure { Log.w("PlayerManager", "Position read failed", it) }
                delay(250)
            }
        }
    }

    private val timelineWindow = Timeline.Window()

    // Start of the playlist window plus the playhead inside it: the moment the
    // broadcaster captured the frame being shown. Both sides of the chat sync
    // then use the server's time base, so the device clock does not matter.
    private fun liveFrameEpochMs(player: ExoPlayer): Long {
        if (currentItem?.isLive != true) return 0L
        val timeline = player.currentTimeline
        val index = player.currentMediaItemIndex
        if (timeline.isEmpty || index !in 0 until timeline.windowCount) return 0L
        val windowStartMs = timeline.getWindow(index, timelineWindow).windowStartTimeMs
        return if (windowStartMs == C.TIME_UNSET) 0L else windowStartMs + player.currentPosition
    }

    // How far the playhead is behind the stream's live edge (the window's
    // default position); 0 for recordings or when the player does not know.
    private fun liveBehindMs(player: ExoPlayer): Long {
        if (currentItem?.isLive != true) return 0L
        val timeline = player.currentTimeline
        val index = player.currentMediaItemIndex
        if (timeline.isEmpty || index !in 0 until timeline.windowCount) return 0L
        val window = timeline.getWindow(index, timelineWindow)
        if (window.defaultPositionMs == C.TIME_UNSET) return 0L
        return (window.defaultPositionMs - player.currentPosition).coerceAtLeast(0L)
    }

    fun stopPositionPolling() {
        positionJob?.cancel()
        positionJob = null
    }

    fun togglePlay() {
        val player = exoPlayer ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun pause() {
        isExplicitlyPausedByUser = true
        exoPlayer?.pause()
    }

    fun resume() {
        isExplicitlyPausedByUser = false
        exoPlayer?.play()
    }

    fun setMuted(muted: Boolean) {
        val player = exoPlayer ?: return
        player.volume = if (muted) 0f else 1f
        dispatch(PlayerEvent.MuteChanged(muted))
    }

    fun setQuality(quality: VideoQuality) {
        val player = exoPlayer ?: return
        selectedQuality = quality
        applyQualityOverride(player, quality)
        dispatch(PlayerEvent.QualitySelected(quality))
        if (!isExplicitlyPausedByUser) {
            player.play()
        }
    }

    fun setAudioOnly() {
        setQuality(VideoQuality.AudioOnly)
    }

    fun stop() {
        stopPositionPolling()
        _position.value = PlaybackPosition()
        _videoSize.value = VideoSize.UNKNOWN
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        selectedQuality = null
        _playbackSpeed.value = 1f
        playbackServiceStarted = false
        dispatch(PlayerEvent.Stopped)
        context.stopService(Intent(context, PlaybackService::class.java))
    }

    // Releases the player entirely; the next play() builds a fresh one.
    // Called by PlaybackService when it is destroyed.
    fun release() {
        stopPositionPolling()
        _position.value = PlaybackPosition()
        _videoSize.value = VideoSize.UNKNOWN
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        exoPlayer?.removeListener(playerListener)
        exoPlayer?.release()
        exoPlayer = null
        selectedQuality = null
        playbackServiceStarted = false
        dispatch(PlayerEvent.Stopped)
    }

    // Re-selects the user's manual quality after the track list changes
    // (e.g. a rendition appears or disappears); skips when the override is
    // already in place, so it cannot loop on its own onTracksChanged.
    private fun reapplySelectedQuality(qualities: List<VideoQuality>) {
        val selected = selectedQuality ?: return
        val player = exoPlayer ?: return
        when {
            selected.isAudioOnly -> {
                if (!player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_VIDEO)) {
                    applyQualityOverride(player, selected)
                }
            }
            selected.isAuto -> {
                val params = player.trackSelectionParameters
                if (params.overrides.isNotEmpty() ||
                    params.disabledTrackTypes.contains(C.TRACK_TYPE_VIDEO)
                ) {
                    applyQualityOverride(player, selected)
                }
            }
            else -> {
                val quality = qualities.firstOrNull { it.label == selected.label } ?: return
                val group = quality.trackGroup ?: return
                val current = player.trackSelectionParameters.overrides[group]
                if (current == null || !current.trackIndices.contains(quality.trackIndex)) {
                    applyQualityOverride(player, quality)
                }
            }
        }
    }

    private fun applyQualityOverride(player: ExoPlayer, quality: VideoQuality) {
        val params = player.trackSelectionParameters.buildUpon()
        when {
            quality.isAudioOnly -> {
                params.setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                params.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            }
            quality.isAuto -> {
                params.setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                params.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            }
            else -> {
                val group = quality.trackGroup ?: return
                params.setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                params.setOverrideForType(TrackSelectionOverride(group, quality.trackIndex))
            }
        }
        player.trackSelectionParameters = params.build()
    }
}
