package com.reda.kickflow.service

import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommands
import com.reda.kickflow.di.PlayerManagerEntryPoint
import com.reda.kickflow.player.PlayerManager
import dagger.hilt.android.EntryPointAccessors

// Hosts the MediaSession so playback keeps going (with a notification and
// system media controls) when the app goes to the background. The session is
// built here, like OpenKick's: the service owns it and releases it (plus the
// player) when destroyed. The PlayerManager comes from the entry point: a
// Service cannot use constructor injection, and field injection is avoided
// (Hilt 2.52 cannot read Kotlin 2.1 metadata).
class PlaybackService : MediaSessionService() {

    private val playerManager: PlayerManager by lazy {
        EntryPointAccessors.fromApplication(
            applicationContext,
            PlayerManagerEntryPoint::class.java,
        ).playerManager()
    }

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        playerManager.initializePlayer()
        val player = playerManager.player ?: return
        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult {
                super.onConnect(session, controller)
                val availablePlayerCommands = Player.Commands.Builder()
                    .addAllCommands()
                    .remove(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .remove(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .remove(Player.COMMAND_SEEK_TO_NEXT)
                    .remove(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .remove(Player.COMMAND_SEEK_FORWARD)
                    .remove(Player.COMMAND_SEEK_BACK)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(SessionCommands.Builder().build())
                    .setAvailablePlayerCommands(availablePlayerCommands)
                    .build()
            }
        }
        mediaSession = MediaSession.Builder(this, player)
            .setCallback(callback)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        playerManager.release()
        super.onDestroy()
    }
}
