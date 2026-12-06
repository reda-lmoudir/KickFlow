package com.reda.kickflow

import android.app.PictureInPictureParams
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reda.kickflow.di.PlayerManagerEntryPoint
import com.reda.kickflow.player.PlayerManager
import com.reda.kickflow.player.PlayerState
import com.reda.kickflow.ui.KickFlowApp
import com.reda.kickflow.ui.LogoSplash
import com.reda.kickflow.ui.SplashFadeMs
import com.reda.kickflow.ui.theme.KickFlowTheme
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val playerManager: PlayerManager by lazy {
        EntryPointAccessors.fromApplication(
            applicationContext,
            PlayerManagerEntryPoint::class.java,
        ).playerManager()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = hiltViewModel()
            val themePreference by viewModel.themePreference.collectAsStateWithLifecycle()
            KickFlowTheme(themePreference = themePreference) {
                var showSplash by remember { mutableStateOf(true) }
                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(SplashFadeMs),
                    label = "splash",
                ) { splash ->
                    if (splash) LogoSplash { showSplash = false }
                    else KickFlowApp(playerManager = playerManager)
                }
            }
        }
    }

    // Leaving the app while the full player is open enters picture-in-picture
    // instead of stopping playback. PiP entry can throw on some devices when
    // the activity is finishing; that must not kill the app.
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (playerManager.isPlayerScreenOpen &&
            playerManager.state.value is PlayerState.Ready
        ) {
            runCatching {
                enterPictureInPictureMode(PictureInPictureParams.Builder().build())
            }
        }
    }
}
