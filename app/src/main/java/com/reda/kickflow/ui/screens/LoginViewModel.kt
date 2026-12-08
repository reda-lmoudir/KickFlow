package com.reda.kickflow.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reda.kickflow.data.auth.AuthRepository
import com.reda.kickflow.data.auth.SignInResult
import com.reda.kickflow.data.auth.clearWebViewSession
import com.reda.kickflow.data.auth.sessionTokenFromCookies
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _checking = MutableStateFlow(false)
    val checking: StateFlow<Boolean> = _checking.asStateFlow()

    private val _signedIn = MutableStateFlow(false)
    val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()

    // Fed with the kick.com cookies of the login WebView every moment they may
    // have changed. Does nothing until the cookies hold a session.
    fun onCookies(cookieHeader: String?, userAgent: String) {
        if (cookieHeader.isNullOrBlank()) return
        if (_checking.value || _signedIn.value) return
        if (sessionTokenFromCookies(cookieHeader) == null) return
        _checking.value = true
        viewModelScope.launch {
            val result = runCatching { authRepository.signIn(cookieHeader, userAgent) }.getOrNull()
            if (result == SignInResult.SUCCESS) {
                // The session now lives in the encrypted store; the WebView's copy goes.
                clearWebViewSession()
                _signedIn.value = true
            }
            _checking.value = false
        }
    }
}
