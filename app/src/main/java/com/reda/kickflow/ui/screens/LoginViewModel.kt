package com.reda.kickflow.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reda.kickflow.data.account.AccountRepository
import com.reda.kickflow.data.account.SignInResult
import com.reda.kickflow.data.account.extractSessionToken
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LoginMessage {
    data object NoToken : LoginMessage
    data object InvalidSession : LoginMessage
    data class Failed(val httpStatus: Int?) : LoginMessage
    data object StorageFailed : LoginMessage
}

data class LoginUiState(
    val checking: Boolean = false,
    val message: LoginMessage? = null,
    val done: Boolean = false,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    // The last token taken from the page's cookies, so the same one is not
    // checked again on every poll.
    private var lastCookieToken: String? = null

    // Called with the page's cookies while the sign-in page is open. When the
    // session cookie shows up (the viewer finished logging in), it is checked
    // and kept.
    fun onCookies(cookieHeader: String?) {
        val token = extractSessionToken(cookieHeader) ?: return
        val current = _state.value
        if (token == lastCookieToken || current.checking || current.done) return
        lastCookieToken = token
        submit(token, fromCookie = true)
    }

    fun submitPasted(text: String) {
        if (_state.value.checking) return
        submit(text, fromCookie = false)
    }

    fun dismissMessage() {
        lastCookieToken = null
        _state.update { it.copy(message = null) }
    }

    private fun submit(input: String, fromCookie: Boolean) {
        _state.update { it.copy(checking = true, message = null) }
        viewModelScope.launch {
            val result = accountRepository.signIn(input)
            _state.value = when (result) {
                is SignInResult.Success -> LoginUiState(done = true)
                // A session cookie that Kick does not accept yet can simply be
                // a visitor cookie from before the login: stay quiet for it.
                SignInResult.EmptyToken ->
                    LoginUiState(message = if (fromCookie) null else LoginMessage.NoToken)
                SignInResult.InvalidSession ->
                    LoginUiState(message = if (fromCookie) null else LoginMessage.InvalidSession)
                is SignInResult.Failed -> LoginUiState(message = LoginMessage.Failed(result.httpStatus))
                SignInResult.StorageFailed -> LoginUiState(message = LoginMessage.StorageFailed)
            }
        }
    }
}
