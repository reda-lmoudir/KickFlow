package com.reda.kickflow.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.reda.kickflow.R
import com.reda.kickflow.kick.models.Channel
import com.reda.kickflow.kick.models.ChannelClip
import com.reda.kickflow.kick.models.ChannelLiveInfo
import com.reda.kickflow.kick.models.ChannelVideo
import com.reda.kickflow.ui.formatDate
import com.reda.kickflow.ui.formatDurationMs
import com.reda.kickflow.ui.formatDurationSec
import com.reda.kickflow.ui.formatViewerCount
import com.reda.kickflow.ui.theme.LiveRed

@Composable
fun ChannelScreen(
    modifier: Modifier = Modifier,
    viewModel: ChannelViewModel = hiltViewModel(),
    onLiveClick: (String) -> Unit = {},
    onVideoClick: (ChannelVideo) -> Unit = {},
    onClipClick: (ChannelClip) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    when (val state = uiState) {
        ChannelUiState.Loading -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }

        is ChannelUiState.Error -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.channel_error_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.channel_error_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = { viewModel.refresh() }) {
                    Text(text = stringResource(R.string.retry))
                }
            }
        }

        is ChannelUiState.Content -> ChannelContent(
            channel = state.channel,
            isFollowed = state.isFollowed,
            videos = state.videos,
            clips = state.clips,
            onToggleFollow = { viewModel.toggleFollow() },
            onLiveClick = { onLiveClick(state.channel.slug) },
            onVideoClick = onVideoClick,
            onClipClick = onClipClick,
            modifier = modifier,
        )
    }
}

@Composable
private fun ChannelContent(
    channel: Channel,
    isFollowed: Boolean,
    videos: ChannelSectionState<ChannelVideo>,
    clips: ChannelSectionState<ChannelClip>,
    onToggleFollow: () -> Unit,
    onLiveClick: () -> Unit,
    onVideoClick: (ChannelVideo) -> Unit,
    onClipClick: (ChannelClip) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        if (channel.bannerUrl != null) {
            AsyncImage(
                model = channel.bannerUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            )
        }
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = channel.avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape),
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = channel.username,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (channel.verified) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.channel_followers, formatViewerCount(channel.followerCount)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (channel.bio != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = channel.bio,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            if (isFollowed) {
                OutlinedButton(
                    onClick = onToggleFollow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.channel_following))
                }
            } else {
                Button(
                    onClick = onToggleFollow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.channel_follow))
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            channel.live?.let { live ->
                LiveSection(
                    live = live,
                    fallbackThumbnailUrl = channel.bannerUrl,
                    onClick = onLiveClick,
                )
            } ?: Text(
                text = stringResource(R.string.channel_offline),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(24.dp))
            ContentSection(
                title = stringResource(R.string.channel_past_broadcasts),
                state = videos,
                emptyText = stringResource(R.string.channel_no_videos),
                key = { it.id },
            ) { video ->
                MediaCard(
                    thumbnailUrl = video.thumbnailUrl,
                    title = video.title,
                    duration = formatDurationMs(video.durationMs),
                    meta = sectionMeta(video.viewCount, video.createdAtEpochMs),
                    onClick = { onVideoClick(video) },
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            ContentSection(
                title = stringResource(R.string.channel_clips),
                state = clips,
                emptyText = stringResource(R.string.channel_no_clips),
                key = { it.id },
            ) { clip ->
                MediaCard(
                    thumbnailUrl = clip.thumbnailUrl,
                    title = clip.title,
                    duration = formatDurationSec(clip.durationSec),
                    meta = sectionMeta(clip.viewCount, clip.createdAtEpochMs),
                    onClick = { onClipClick(clip) },
                )
            }
        }
    }
}

@Composable
private fun sectionMeta(viewCount: Long, createdAtEpochMs: Long?): String {
    val views = stringResource(R.string.views_count, formatViewerCount(viewCount))
    val date = formatDate(createdAtEpochMs)
    return if (date.isEmpty()) views else "$views · $date"
}

@Composable
private fun <T> ContentSection(
    title: String,
    state: ChannelSectionState<T>,
    emptyText: String,
    key: (T) -> Any,
    card: @Composable (T) -> Unit,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(12.dp))
        when (state) {
            ChannelSectionState.Loading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }

            ChannelSectionState.Failed -> Text(
                text = stringResource(R.string.channel_section_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            is ChannelSectionState.Loaded -> if (state.items.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.items, key = key) { item -> card(item) }
                }
            }
        }
    }
}

@Composable
private fun MediaCard(
    thumbnailUrl: String?,
    title: String,
    duration: String,
    meta: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(280.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp)),
        ) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Text(
                text = duration,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LiveSection(
    live: ChannelLiveInfo,
    fallbackThumbnailUrl: String?,
    onClick: () -> Unit,
) {
    // The live frame is the channel's live thumbnail; the banner is the
    // fallback if it fails to load, so the section never shows an empty box.
    var imageFailed by remember { mutableStateOf(false) }
    val imageUrl = if (imageFailed) fallbackThumbnailUrl else live.thumbnailUrl
    Column {
        if (imageUrl != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClick),
            ) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onError = { imageFailed = true },
                    modifier = Modifier.fillMaxSize(),
                )
                Text(
                    text = stringResource(R.string.live_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(LiveRed)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
        Text(
            text = live.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = buildString {
                append(stringResource(R.string.viewers_count, formatViewerCount(live.viewerCount)))
                live.categoryName?.let { append(" · $it") }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
