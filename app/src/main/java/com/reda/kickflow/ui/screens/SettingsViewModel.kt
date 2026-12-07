package com.reda.kickflow.ui.screens

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reda.kickflow.data.account.AccountRepository
import com.reda.kickflow.data.account.KickWebSession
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// The Kick account row in Settings.
sealed interface SettingsAccount {
    data object Loading : SettingsAccount
    data object SignedOut : SettingsAccount
    data class SignedIn(val username: String?) : SettingsAccount
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val accountRepository: AccountRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val account: StateFlow<SettingsAccount> = accountRepository.session
        .map { session ->
            if (session == null) SettingsAccount.SignedOut else SettingsAccount.SignedIn(session.username)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsAccount.Loading)

    fun signOut() {
        viewModelScope.launch {
            accountRepository.signOut()
            KickWebSession.clearCookies()
        }
    }

    val themePreference: StateFlow<ThemePreference> = settingsRepository.themePreference
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemePreference.SYSTEM)

    // The last recorded crash trace, if any; null means no crash was recorded.
    private val _crashLog = MutableStateFlow<String?>(readCrashLog(context.cacheDir))
    val crashLog: StateFlow<String?> = _crashLog.asStateFlow()

    fun setThemePreference(preference: ThemePreference) {
        viewModelScope.launch {
            // A DataStore write failure must not kill the app.
            runCatching { settingsRepository.setThemePreference(preference) }
        }
    }

    fun clearDiagnostics() {
        clearCrashLog(context.cacheDir)
        _crashLog.value = null
    }
}
