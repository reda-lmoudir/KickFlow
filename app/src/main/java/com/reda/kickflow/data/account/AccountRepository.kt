package com.reda.kickflow.data.account

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.reda.kickflow.kick.KickAccountApi
import com.reda.kickflow.kick.httpStatus
import com.reda.kickflow.kick.models.AccountFollow
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.accountDataStore: DataStore<Preferences> by preferencesDataStore(name = "account")

// A signed-in Kick account: the session token (decrypted, in memory only)
// and the username when Kick told us.
data class KickSession(
    val token: String,
    val username: String?,
)

sealed interface SignInResult {
    data class Success(val username: String?) : SignInResult
    data object EmptyToken : SignInResult

    // Kick answered 401: the token is not a valid session.
    data object InvalidSession : SignInResult

    // Anything else (blocked by Kick's protection, offline, unreadable answer).
    data class Failed(val httpStatus: Int?) : SignInResult
    data object StorageFailed : SignInResult
}

@Singleton
class AccountRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: KickAccountApi,
    private val cipher: TokenCipher,
) {
    private val tokenKey = stringPreferencesKey("session_token_enc")
    private val usernameKey = stringPreferencesKey("username")

    // null = signed out. A stored token that can no longer be decrypted
    // (restored backup, reset keystore) counts as signed out.
    val session: Flow<KickSession?> = context.accountDataStore.data
        .map { prefs ->
            val encrypted = prefs[tokenKey] ?: return@map null
            val token = runCatching { cipher.decrypt(encrypted) }.getOrNull() ?: return@map null
            KickSession(token = token, username = prefs[usernameKey])
        }
        .catch { emit(null) }
        .distinctUntilChanged()

    suspend fun followedChannels(session: KickSession): Result<List<AccountFollow>> =
        api.followedChannels(session.token)

    // Checks the token against Kick (first page of follows) before keeping it.
    suspend fun signIn(input: String): SignInResult {
        val token = parseSessionTokenInput(input) ?: return SignInResult.EmptyToken
        val check = api.followedChannels(token, maxPages = 1)
        check.exceptionOrNull()?.let { error ->
            return if (error.httpStatus == 401) {
                SignInResult.InvalidSession
            } else {
                SignInResult.Failed(error.httpStatus)
            }
        }
        val username = api.username(token)
        return try {
            val encrypted = cipher.encrypt(token)
            context.accountDataStore.edit { prefs ->
                prefs[tokenKey] = encrypted
                if (username != null) prefs[usernameKey] = username else prefs.remove(usernameKey)
            }
            SignInResult.Success(username)
        } catch (e: Exception) {
            SignInResult.StorageFailed
        }
    }

    suspend fun signOut() {
        runCatching {
            context.accountDataStore.edit { prefs ->
                prefs.remove(tokenKey)
                prefs.remove(usernameKey)
            }
        }
    }
}
