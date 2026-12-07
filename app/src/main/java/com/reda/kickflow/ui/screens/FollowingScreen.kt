package com.reda.kickflow.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.reda.kickflow.R
import com.reda.kickflow.ui.EmptyState
import com.reda.kickflow.ui.formatViewerCount
import com.reda.kickflow.ui.theme.LiveRed

// The channels the viewer follows — those of the signed-in Kick account plus
// the ones followed inside the app — with who is live now first and the
// offline ones after. Signing in to Kick is optional.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowingScreen(
    modifier: Modifier = Modifier,
    viewModel: FollowingViewModel = hiltViewModel(),
    onChannelClick: (String) -> Unit = {},
    onSignInClick: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val refreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()

    when (val state = uiState) {
        FollowingUiState.Loading -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator()
                Text(
                    text = stringResource(R.string.following_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        is FollowingUiState.Content -> PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { viewModel.refresh() },
            modifier = modifier.fillMaxSize(),
        ) {
            val shown = applyFollowingFilter(state.channels, filter)
            val live = shown.filter { it.isLive }
            val offline = shown.filter { !it.isLive }
            val banner = accountBanner(state.account)
            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                banner?.let { b ->
                    item(key = "account-banner") {
                        AccountBanner(
                            message = b.message,
                            actionLabel = stringResource(b.actionLabelRes),
                            onAction = if (b.opensSignIn) onSignInClick else ({ viewModel.refresh() }),
                            filled = b.opensSignIn,
                        )
                    }
                }
                if (state.channels.isNotEmpty()) {
                    item(key = "filters") {
                        FilterRow(
                            selected = filter,
                            onSelect = { viewModel.setFilter(it) },
                        )
                    }
                    if (shown.isEmpty()) {
                        item(key = "filter-empty") {
                            Text(
                                text = stringResource(R.string.following_filter_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                            )
                        }
                    }
                }
                if (state.channels.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(
                            icon = Icons.Filled.Group,
                            title = stringResource(R.string.following_empty_title),
                            message = stringResource(R.string.following_empty_message),
                            modifier = Modifier.padding(top = 48.dp),
                        )
                    }
                }
                if (live.isNotEmpty()) {
                    item(key = "header-live") {
                        SectionHeader(stringResource(R.string.following_live_header, live.size))
                    }
                    items(live, key = { "live-${it.slug}" }) { channel ->
                        FollowingRow(
                            channel = channel,
                            onClick = { onChannelClick(channel.slug) },
                        )
                    }
                }
                if (offline.isNotEmpty()) {
                    item(key = "header-offline") {
                        SectionHeader(stringResource(R.string.following_offline_header, offline.size))
                    }
                    items(offline, key = { "offline-${it.slug}" }) { channel ->
                        FollowingRow(
                            channel = channel,
                            onClick = { onChannelClick(channel.slug) },
                        )
                    }
                }
            }
        }
    }
}

private class BannerContent(
    val message: String,
    val actionLabelRes: Int,
    val opensSignIn: Boolean,
)

// The card above the list: an invitation to sign in, or why the account's
// follows are missing. Nothing is shown while the account loaded fine.
@Composable
private fun accountBanner(status: AccountStatus): BannerContent? = when (status) {
    AccountStatus.SignedIn -> null
    AccountStatus.SignedOut -> BannerContent(
        message = stringResource(R.string.following_sign_in_message),
        actionLabelRes = R.string.sign_in,
        opensSignIn = true,
    )
    AccountStatus.SessionExpired -> BannerContent(
        message = stringResource(R.string.following_session_expired),
        actionLabelRes = R.string.sign_in,
        opensSignIn = true,
    )
    is AccountStatus.LoadFailed -> BannerContent(
        message = if (status.httpStatus != null) {
            stringResource(R.string.following_account_failed_http, status.httpStatus)
        } else {
            stringResource(R.string.following_account_failed)
        },
        actionLabelRes = R.string.retry,
        opensSignIn = false,
    )
}

@Composable
private fun AccountBanner(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    filled: Boolean,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (filled) {
                Button(
                    onClick = onAction,
                    modifier = Modifier.padding(top = 12.dp),
                ) { Text(actionLabel) }
            } else {
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.padding(top = 4.dp),
                ) { Text(actionLabel) }
            }
        }
    }
}

@Composable
private fun FilterRow(
    selected: FollowingFilter,
    onSelect: (FollowingFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = selected == FollowingFilter.ALL,
            onClick = { onSelect(FollowingFilter.ALL) },
            label = { Text(stringResource(R.string.following_filter_all)) },
        )
        FilterChip(
            selected = selected == FollowingFilter.LIVE,
            onClick = { onSelect(FollowingFilter.LIVE) },
            label = { Text(stringResource(R.string.following_filter_live)) },
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun FollowingRow(
    channel: FollowingChannel,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            AsyncImage(
                model = channel.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .alpha(if (channel.isLive) 1f else 0.6f),
            )
            if (channel.isLive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(14.dp)
                        .background(MaterialTheme.colorScheme.background, CircleShape)
                        .padding(2.dp)
                        .background(LiveRed, CircleShape),
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (channel.isLive) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (channel.isLive) {
                if (!channel.title.isNullOrBlank()) {
                    Text(
                        text = channel.title,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!channel.categoryName.isNullOrBlank()) {
                    Text(
                        text = channel.categoryName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.channel_offline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (channel.isLive) {
            Spacer(modifier = Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.live_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .background(LiveRed, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Text(
                    text = formatViewerCount(channel.viewerCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
