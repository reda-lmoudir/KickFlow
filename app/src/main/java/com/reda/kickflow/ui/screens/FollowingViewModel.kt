package com.reda.kickflow.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reda.kickflow.data.account.AccountRepository
import com.reda.kickflow.data.account.KickSession
import com.reda.kickflow.data.local.FollowedChannelEntity
import com.reda.kickflow.data.repository.ChannelRepository
import com.reda.kickflow.data.repository.FollowedChannelStatus
import com.reda.kickflow.kick.httpStatus
import com.reda.kickflow.kick.models.AccountFollow
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

// A followed channel: one the signed-in Kick account follows and/or one
// followed inside KickFlow (local Room follow), with who is live now first.
data class FollowingChannel(
    val slug: String,
    val name: String,
    val avatarUrl: String?,
    val isLive: Boolean,
    val title: String?,
    val categoryName: String?,
    val viewerCount: Long,
)

// The channels of the Kick account come first-hand (they already carry live
// status); follows made only inside KickFlow are added when the account does
// not have them. Live channels first (most viewers first), then offline ones
// by name.
fun mergeFollowing(
    local: List<FollowedChannelStatus>,
    account: List<AccountFollow> = emptyList(),
): List<FollowingChannel> {
    val fromAccount = account.map {
        FollowingChannel(
            slug = it.slug,
            name = it.name,
            avatarUrl = it.avatarUrl,
            isLive = it.isLive,
            title = it.title?.takeIf { title -> title.isNotBlank() },
            categoryName = it.categoryName?.takeIf { category -> category.isNotBlank() },
            viewerCount = if (it.isLive) it.viewerCount else 0L,
        )
    }
    val inAccount = fromAccount.map { it.slug.lowercase() }.toSet()
    val fromLocal = local
        .filter { it.channel.slug.lowercase() !in inAccount }
        .map {
            val live = it.live
            FollowingChannel(
                slug = it.channel.slug,
                name = it.channel.displayName,
                avatarUrl = it.channel.avatarUrl,
                isLive = live != null,
                title = live?.title?.takeIf { title -> title.isNotBlank() },
                categoryName = live?.categoryName,
                viewerCount = live?.viewerCount ?: 0L,
            )
        }
    return (fromAccount + fromLocal).sortedWith(
        compareByDescending<FollowingChannel> { it.isLive }
            .thenByDescending { it.viewerCount }
            .thenBy { it.name.lowercase() },
    )
}

// The chips above the list.
enum class FollowingFilter { ALL, LIVE }

fun applyFollowingFilter(
    channels: List<FollowingChannel>,
    filter: FollowingFilter,
): List<FollowingChannel> = when (filter) {
    FollowingFilter.ALL -> channels
    FollowingFilter.LIVE -> channels.filter { it.isLive }
}

// How the Kick account part of the page stands.
sealed interface AccountStatus {
    data object SignedOut : AccountStatus

    // The saved session was refused by Kick (401) and has been removed.
    data object SessionExpired : AccountStatus
    data object SignedIn : AccountStatus

    // Signed in, but the account's follows could not be loaded this time.
    data class LoadFailed(val httpStatus: Int?) : AccountStatus
}

sealed interface FollowingUiState {
    data object Loading : FollowingUiState
    data class Content(
        val channels: List<FollowingChannel>,
        val account: AccountStatus = AccountStatus.SignedOut,
    ) : FollowingUiState
}

@HiltViewModel
class FollowingViewModel @Inject constructor(
    private val channelRepository: ChannelRepository,
    private val accountRepository: AccountRepository,
) : ViewModel() {

    // Set when Kick refuses the saved session, until the next sign-in.
    @Volatile
    private var sessionExpired = false

    private val _uiState = MutableStateFlow<FollowingUiState>(FollowingUiState.Loading)
    val uiState: StateFlow<FollowingUiState> = _uiState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val refreshTick = MutableStateFlow(0)

    private val _filter = MutableStateFlow(FollowingFilter.ALL)
    val filter: StateFlow<FollowingFilter> = _filter.asStateFlow()

    init {
        viewModelScope.launch {
            // Reloads when the app's own follows change, when the Kick account
            // signs in or out, and on pull-to-refresh. A Room or network
            // failure shows what is available instead of killing the app.
            combine(
                channelRepository.followedChannels().catch { emit(emptyList()) },
                accountRepository.session,
                refreshTick,
            ) { local, session, _ -> local to session }
                .collectLatest { (local, session) ->
                    _isRefreshing.value = _uiState.value is FollowingUiState.Content
                    _uiState.value = load(local, session)
                    _isRefreshing.value = false
                }
        }
    }

    fun refresh() {
        refreshTick.value++
    }

    fun setFilter(filter: FollowingFilter) {
        _filter.value = filter
    }

    private suspend fun load(
        local: List<FollowedChannelEntity>,
        session: KickSession?,
    ): FollowingUiState.Content {
        var account: List<AccountFollow> = emptyList()
        var status: AccountStatus =
            if (sessionExpired) AccountStatus.SessionExpired else AccountStatus.SignedOut

        if (session != null) {
            sessionExpired = false
            val result = accountRepository.followedChannels(session)
            val error = result.exceptionOrNull()
            if (error == null) {
                account = result.getOrDefault(emptyList())
                status = AccountStatus.SignedIn
            } else if (error.httpStatus == 401) {
                // Only 401 means the session is gone; a 403 or a network
                // failure must not sign the viewer out.
                sessionExpired = true
                status = AccountStatus.SessionExpired
                accountRepository.signOut()
            } else {
                status = AccountStatus.LoadFailed(error.httpStatus)
            }
        }

        // Only the follows the account does not already have need their own
        // live-status request.
        val inAccount = account.map { it.slug.lowercase() }.toSet()
        val localOnly = local.filter { it.slug.lowercase() !in inAccount }
        val localStatuses = runCatching { channelRepository.statusFor(localOnly) }
            .getOrElse { localOnly.map { FollowedChannelStatus(channel = it, live = null) } }
        return FollowingUiState.Content(
            channels = mergeFollowing(localStatuses, account),
            account = status,
        )
    }
}
