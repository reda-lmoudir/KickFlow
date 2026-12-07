package com.reda.kickflow.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter

// Builds the ExoPlayer and its parts in one place, Flow-style: the manager
// asks for a player, it never assembles one itself. The buffer profile is
// one choice for the whole app (live and recordings share it — Kick's HLS
// live edge is short, so a long buffer would only add latency).

// How much the player buffers ahead before it may start, and how much it
// keeps at most. 15s min / 50s max keeps rebuffering rare on a phone
// without holding a whole VOD in memory.
private const val MIN_BUFFER_MS = 15_000
private const val MAX_BUFFER_MS = 50_000
private const val BUFFER_FOR_PLAYBACK_MS = 2_500
private const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 5_000

object PlayerFactory {

    fun createBandwidthMeter(context: Context): DefaultBandwidthMeter =
        DefaultBandwidthMeter.Builder(context).build()

    fun createTrackSelector(context: Context): DefaultTrackSelector =
        DefaultTrackSelector(context)

    fun createLoadControl(): DefaultLoadControl =
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                MIN_BUFFER_MS,
                MAX_BUFFER_MS,
                BUFFER_FOR_PLAYBACK_MS,
                BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
            )
            .build()

    fun createPlayer(
        context: Context,
        listener: Player.Listener? = null,
    ): ExoPlayer {
        val player = ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setTrackSelector(createTrackSelector(context))
            .setLoadControl(createLoadControl())
            .setBandwidthMeter(createBandwidthMeter(context))
            .build()
            .apply {
                // Seeks land on the nearest sync sample: precise enough for
                // the seek bar, without decoding from a distant keyframe.
                setSeekParameters(SeekParameters.CLOSEST_SYNC)
                listener?.let { addListener(it) }
                playWhenReady = true
            }
        return player
    }
}
