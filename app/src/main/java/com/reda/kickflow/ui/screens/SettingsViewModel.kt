package com.reda.kickflow.ui.screens

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reda.kickflow.data.auth.AuthRepository
import com.reda.kickflow.data.auth.AuthState
import com.reda.kickflow.data.auth.clearWebViewSession
import com.reda.kickflow.data.settings.SettingsRepository
import com.reda.kickflow.data.settings.ThemePreference
import com.reda.kickflow.data.settings.clearCrashLog
import com.reda.kickflow.data.settings.readCrashLog
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val themePreference: StateFlow<ThemePreference> = settingsRepository.themePreference
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemePreference.SYSTEM)

    val authState: StateFlow<AuthState> = authRepository.state

    // The last recorded crash trace, if any; null means no crash was recorded.
    private val _crashLog = MutableStateFlow<String?>(readCrashLog(context.cacheDir))
    val crashLog: StateFlow<String?> = _crashLog.asStateFlow()

    fun setThemePreference(preference: ThemePreference) {
        viewModelScope.launch {
            // A DataStore write failure must not kill the app.
            runCatching { settingsRepository.setThemePreference(preference) }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
            clearWebViewSession()
        }
    }

    fun clearDiagnostics() {
        clearCrashLog(context.cacheDir)
        _crashLog.value = null
    }
}
