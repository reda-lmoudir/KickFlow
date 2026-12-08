package com.reda.kickflow.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reda.kickflow.data.auth.AuthRepository
import com.reda.kickflow.data.auth.AuthState
import com.reda.kickflow.data.local.FollowedChannelEntity
import com.reda.kickflow.data.repository.ChannelRepository
import com.reda.kickflow.data.repository.FollowedChannelStatus
import com.reda.kickflow.kick.models.AccountFollowedChannel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

// A channel on the Following page: followed on the signed-in Kick account
// and/or followed inside KickFlow (local Room follow).
data class FollowingChannel(
    val slug: String,
    val name: String,
    val avatarUrl: String?,
    val isLive: Boolean,
    val title: String?,
    val categoryName: String?,
    val viewerCount: Long,
)

// Live channels first (most viewers first), then offline ones by name.
// A channel followed both on the account and locally shows once, with the
// account's entry (it already carries Kick's live status).
fun mergeFollowing(
    local: List<FollowedChannelStatus>,
    account: List<FollowingChannel> = emptyList(),
): List<FollowingChannel> {
    val fromLocal = local.map {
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
    val accountSlugs = account.map { it.slug.lowercase() }.toSet()
    return (account + fromLocal.filter { it.slug.lowercase() !in accountSlugs })
        .sortedWith(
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

// What the page says about the Kick account, above the list.
sealed interface FollowingAccount {
    // No account linked (or its session just expired).
    data class SignedOut(val sessionExpired: Boolean) : FollowingAccount

    // Signed in; loadFailed means the account's channels could not be fetched
    // this time (only the app's own follows are shown).
    data class SignedIn(val username: String?, val loadFailed: Boolean) : FollowingAccount
}

sealed interface FollowingUiState {
    data object Loading : FollowingUiState
    data class Content(
        val channels: List<FollowingChannel>,
        val account: FollowingAccount = FollowingAccount.SignedOut(sessionExpired = false),
    ) : FollowingUiState
}

// Status lookups for channels whose live state Kick did not include are
// made a few at a time, so a long follow list does not open hundreds of
// connections at once.
private const val STATUS_BATCH = 8

@HiltViewModel
class FollowingViewModel @Inject constructor(
    private val channelRepository: ChannelRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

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
                authRepository.state.filter { it !is AuthState.Unknown },
                refreshTick,
            ) { local, auth, _ -> local to auth }
                .collectLatest { (local, auth) ->
                    _isRefreshing.value = _uiState.value is FollowingUiState.Content
                    _uiState.value = load(local, auth)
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
        auth: AuthState,
    ): FollowingUiState.Content {
        var accountChannels = emptyList<FollowingChannel>()
        var account: FollowingAccount = FollowingAccount.SignedOut(
            sessionExpired = (auth as? AuthState.SignedOut)?.sessionExpired == true,
        )

        if (auth is AuthState.SignedIn) {
            val result = authRepository.followedChannels()
            // A rejected session (401) already flipped the auth state to
            // SignedOut; the reload that follows shows the sign-in prompt.
            // This pass must not claim "signed in" for it.
            val rejected = authRepository.state.value !is AuthState.SignedIn
            account = if (rejected) {
                FollowingAccount.SignedOut(sessionExpired = true)
            } else {
                FollowingAccount.SignedIn(
                    username = auth.session.username,
                    loadFailed = result.isFailure,
                )
            }
            result.getOrNull()?.let { accountChannels = resolveAccountChannels(it) }
        }

        // Channels followed only in the app still need their live status;
        // the ones the account already covers do not.
        val accountSlugs = accountChannels.map { it.slug.lowercase() }.toSet()
        val localOnly = local.filter { it.slug.lowercase() !in accountSlugs }
        val localStatuses = runCatching { channelRepository.statusFor(localOnly) }
            .getOrElse { localOnly.map { FollowedChannelStatus(channel = it, live = null) } }

        return FollowingUiState.Content(
            channels = mergeFollowing(localStatuses, accountChannels),
            account = account,
        )
    }

    // Kick's followed list normally says who is live. When it does not for
    // some entries, those are looked up on the channel endpoint instead
    // (a failed lookup counts as offline).
    private suspend fun resolveAccountChannels(
        channels: List<AccountFollowedChannel>,
    ): List<FollowingChannel> {
        val unknown = channels.filter { it.isLive == null }
        val looked = HashMap<String, FollowedChannelStatus>()
        for (batch in unknown.chunked(STATUS_BATCH)) {
            val statuses = runCatching {
                channelRepository.statusFor(batch.map { it.toEntity() })
            }.getOrElse { batch.map { FollowedChannelStatus(it.toEntity(), live = null) } }
            statuses.forEach { looked[it.channel.slug.lowercase()] = it }
        }
        return channels.map { channel ->
            val status = looked[channel.slug.lowercase()]
            if (channel.isLive == null) {
                val live = status?.live
                FollowingChannel(
                    slug = channel.slug,
                    name = channel.username,
                    avatarUrl = channel.avatarUrl,
                    isLive = live != null,
                    title = live?.title?.takeIf { it.isNotBlank() },
                    categoryName = live?.categoryName,
                    viewerCount = live?.viewerCount ?: 0L,
                )
            } else {
                val isLive = channel.isLive == true
                FollowingChannel(
                    slug = channel.slug,
                    name = channel.username,
                    avatarUrl = channel.avatarUrl,
                    isLive = isLive,
                    title = channel.title?.takeIf { isLive && it.isNotBlank() },
                    categoryName = channel.categoryName?.takeIf { isLive },
                    viewerCount = if (isLive) channel.viewerCount ?: 0L else 0L,
                )
            }
        }
    }

    private fun AccountFollowedChannel.toEntity() = FollowedChannelEntity(
        slug = slug,
        channelId = channelId ?: 0L,
        displayName = username,
        avatarUrl = avatarUrl,
        followedAtEpochMs = 0L,
    )
}
