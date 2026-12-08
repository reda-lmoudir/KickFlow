package com.reda.kickflow.data.auth

import com.reda.kickflow.kick.KickAccount
import com.reda.kickflow.kick.KickError
import com.reda.kickflow.kick.KickException
import com.reda.kickflow.kick.models.AccountFollowedChannel
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AuthState {
    // The stored session has not been read yet (first moments after launch).
    data object Unknown : AuthState

    // sessionExpired: Kick rejected the stored session, so it was dropped.
    data class SignedOut(val sessionExpired: Boolean = false) : AuthState

    data class SignedIn(val session: KickSession) : AuthState
}

enum class SignInResult {
    SUCCESS,

    // No login yet: the cookies do not hold a session, or Kick said 401.
    NOT_SIGNED_IN,
}

@Singleton
class AuthRepository @Inject constructor(
    private val store: SessionStore,
    private val account: KickAccount,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<AuthState>(AuthState.Unknown)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    init {
        scope.launch {
            // Do not overwrite a sign-in that finished while the file was being read.
            val stored = store.load()
            _state.compareAndSet(
                AuthState.Unknown,
                if (stored != null) AuthState.SignedIn(stored) else AuthState.SignedOut(),
            )
        }
    }

    // Called with the kick.com cookies of the login WebView. Returns NOT_SIGNED_IN
    // while the cookies hold no session (the user is still on the login page).
    // Only an explicit 401 from Kick rejects a session; if Kick cannot be reached
    // to double-check, the session is kept and the Following page shows the
    // problem with a retry, rather than throwing away a good login.
    suspend fun signIn(cookieHeader: String, userAgent: String): SignInResult {
        val token = sessionTokenFromCookies(cookieHeader) ?: return SignInResult.NOT_SIGNED_IN
        var session = KickSession(token = token, cookieHeader = cookieHeader, userAgent = userAgent)

        val user = account.currentUser(session)
        val failure = user.exceptionOrNull()
        if (failure is KickException && failure.error == KickError.Http(401)) {
            return SignInResult.NOT_SIGNED_IN
        }
        user.getOrNull()?.let {
            session = session.copy(username = it.username, avatarUrl = it.avatarUrl)
        }

        withContext(Dispatchers.IO) { store.save(session) }
        _state.value = AuthState.SignedIn(session)
        return SignInResult.SUCCESS
    }

    suspend fun signOut() {
        withContext(Dispatchers.IO) { store.clear() }
        _state.value = AuthState.SignedOut()
    }

    // The channels the signed-in account follows. A 401 means Kick no longer
    // accepts the session: it is dropped and the state flips to SignedOut
    // (sessionExpired) so the UI asks for a new login.
    suspend fun followedChannels(): Result<List<AccountFollowedChannel>> {
        val session = (_state.value as? AuthState.SignedIn)?.session
            ?: return Result.success(emptyList())
        val result = account.followedChannels(session)
        val failure = result.exceptionOrNull()
        if (failure is KickException && failure.error == KickError.Http(401)) {
            withContext(Dispatchers.IO) { store.clear() }
            _state.value = AuthState.SignedOut(sessionExpired = true)
        }
        return result
    }
}
