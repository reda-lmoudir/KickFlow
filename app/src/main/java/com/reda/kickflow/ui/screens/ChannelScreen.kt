package com.reda.kickflow.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.reda.kickflow.ui.formatDurationMs
import com.reda.kickflow.ui.formatDurationSec
import com.reda.kickflow.ui.formatLiveDuration
import com.reda.kickflow.ui.formatRelativeDate
import com.reda.kickflow.ui.formatViewerCount
import com.reda.kickflow.ui.theme.KickGreen
import com.reda.kickflow.ui.theme.LiveRed

/**
 * Channel page, modelled on real Kick — not on coloured badges.
 *
 * Kick tells the three kinds apart by *where* they are and *what* is on
 * the thumbnail, not by a coloured label on every card:
 *
 *  - LIVE is the hero at the top of its own tab: full-width 16:9 frame,
 *    red LIVE badge top-left and viewer count bottom-left, exactly like
 *    a live card on Home. The avatar also gets a red ring while live.
 *    A VOD or a clip never carries a LIVE badge.
 *  - VODs ("Videos" tab, "Past broadcasts" heading) are a full-width
 *    list, one per row: 16:9 thumbnail with the duration bottom-right,
 *    then title and "views · date" underneath.
 *  - Clips ("Clips" tab) are a 2-column grid of smaller cards, each
 *    with the duration bottom-right and a small scissors mark top-left.
 *    Short + grid = clip at a glance, without reading anything.
 *
 * The tabs are Kick's own: plain text with a green underline on the
 * selected one. The v1 blue/purple VOD/CLIP badges and coloured chips
 * are gone — they looked nothing like Kick.
 *
 * The videos list from the API never contains the live stream itself
 * (KickWeb.channelVideos already filters `isLive` out), so a VOD card
 * can never be mistaken for the live one.
 */
private enum class ChannelTab {
    LIVE, VIDEOS, CLIPS
}

// How a Videos/Clips list is ordered. NEWEST is the API order (newest
// first); MOST_VIEWED sorts locally by view count.
private enum class ChannelSort {
    NEWEST,
    MOST_VIEWED,
}

private fun <T> sortedByChannelSort(
    items: List<T>,
    sort: ChannelSort,
    createdAtEpochMs: (T) -> Long?,
    viewCount: (T) -> Long,
): List<T> = when (sort) {
    ChannelSort.NEWEST -> items.sortedByDescending { createdAtEpochMs(it) ?: 0L }
    ChannelSort.MOST_VIEWED -> items.sortedByDescending { viewCount(it) }
}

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
    val isLive = channel.live != null
    // Kick opens on the live stream when there is one, otherwise on videos.
    var selectedTab by remember(channel.slug) {
        mutableStateOf(if (isLive) ChannelTab.LIVE else ChannelTab.VIDEOS)
    }
    // Each list keeps its own sort; both reset when opening another channel.
    var videosSort by remember(channel.slug) { mutableStateOf(ChannelSort.NEWEST) }
    var clipsSort by remember(channel.slug) { mutableStateOf(ChannelSort.NEWEST) }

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
                    .aspectRatio(16f / 6f),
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
                        .clip(CircleShape)
                        // Red ring while live, like Kick — the only place
                        // red appears outside a live thumbnail.
                        .border(
                            width = if (isLive) 3.dp else 2.dp,
                            color = if (isLive) LiveRed else MaterialTheme.colorScheme.background,
                            shape = CircleShape,
                        ),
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
                    // YouTube-style stats line: @handle · followers · videos.
                    // The video count only shows once the videos have loaded.
                    val followersText = stringResource(
                        R.string.channel_followers,
                        formatViewerCount(channel.followerCount),
                    )
                    val videoCount = (videos as? ChannelSectionState.Loaded)?.items?.size
                    val videosText = videoCount?.let {
                        stringResource(R.string.channel_videos_count, it.toString())
                    }
                    val statsLine = listOfNotNull(
                        "@${channel.slug}",
                        followersText,
                        videosText,
                    ).joinToString(" · ")
                    Text(
                        text = statsLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isLive) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.live_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(LiveRed)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                // YouTube-style pill on the right of the header row,
                // instead of a full-width button below the bio.
                if (isFollowed) {
                    OutlinedButton(onClick = onToggleFollow) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.channel_following))
                    }
                } else {
                    Button(onClick = onToggleFollow) {
                        Text(text = stringResource(R.string.channel_follow))
                    }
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
            ChannelTabs(
                selectedTab = selectedTab,
                onSelect = { selectedTab = it },
            )

            when (selectedTab) {
                ChannelTab.LIVE -> {
                    Spacer(modifier = Modifier.height(16.dp))
                    channel.live?.let { live ->
                        LiveSection(
                            live = live,
                            fallbackThumbnailUrl = channel.bannerUrl,
                            onClick = onLiveClick,
                        )
                    } ?: OfflineSection(onBrowseVideos = { selectedTab = ChannelTab.VIDEOS })
                }
                ChannelTab.VIDEOS -> {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.channel_past_broadcasts),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    when (videos) {
                        ChannelSectionState.Loading -> SectionSpinner()
                        ChannelSectionState.Failed -> SectionError()
                        is ChannelSectionState.Loaded -> if (videos.items.isEmpty()) {
                            SectionEmpty(text = stringResource(R.string.channel_no_videos))
                        } else {
                            SortChips(
                                sort = videosSort,
                                onSelect = { videosSort = it },
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            val sortedVideos = sortedByChannelSort(
                                videos.items,
                                videosSort,
                                createdAtEpochMs = { it.createdAtEpochMs },
                                viewCount = { it.viewCount },
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                sortedVideos.forEach { video ->
                                    VodCard(
                                        video = video,
                                        onClick = { onVideoClick(video) },
                                    )
                                }
                            }
                        }
                    }
                }
                ChannelTab.CLIPS -> {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.channel_clips),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    when (clips) {
                        ChannelSectionState.Loading -> SectionSpinner()
                        ChannelSectionState.Failed -> SectionError()
                        is ChannelSectionState.Loaded -> if (clips.items.isEmpty()) {
                            SectionEmpty(text = stringResource(R.string.channel_no_clips))
                        } else {
                            SortChips(
                                sort = clipsSort,
                                onSelect = { clipsSort = it },
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            val sortedClips = sortedByChannelSort(
                                clips.items,
                                clipsSort,
                                createdAtEpochMs = { it.createdAtEpochMs },
                                viewCount = { it.viewCount },
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                sortedClips.chunked(2).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        row.forEach { clip ->
                                            ClipCard(
                                                clip = clip,
                                                onClick = { onClipClick(clip) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        // Keep the grid aligned on an odd last row.
                                        if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ChannelTabs(
    selectedTab: ChannelTab,
    onSelect: (ChannelTab) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        ChannelTabItem(
            label = stringResource(R.string.channel_tab_live),
            selected = selectedTab == ChannelTab.LIVE,
            onClick = { onSelect(ChannelTab.LIVE) },
        )
        ChannelTabItem(
            label = stringResource(R.string.channel_tab_videos),
            selected = selectedTab == ChannelTab.VIDEOS,
            onClick = { onSelect(ChannelTab.VIDEOS) },
        )
        ChannelTabItem(
            label = stringResource(R.string.channel_tab_clips),
            selected = selectedTab == ChannelTab.CLIPS,
            onClick = { onSelect(ChannelTab.CLIPS) },
        )
    }
}

@Composable
private fun ChannelTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        // The column must hug the label. The underline below uses
        // fillMaxWidth, and without this the column would stretch to the
        // full row width — each tab would take the whole row, pushing
        // Videos and Clips off-screen, leaving only a centred "Live"
        // with a full-width line.
        modifier = Modifier
            .width(IntrinsicSize.Max)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(vertical = 8.dp),
        )
        // Kick's green underline on the active tab, nothing else.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (selected) KickGreen else Color.Transparent),
        )
    }
}

@Composable
private fun SortChips(
    sort: ChannelSort,
    onSelect: (ChannelSort) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = sort == ChannelSort.NEWEST,
            onClick = { onSelect(ChannelSort.NEWEST) },
            label = { Text(stringResource(R.string.channel_sort_newest)) },
        )
        FilterChip(
            selected = sort == ChannelSort.MOST_VIEWED,
            onClick = { onSelect(ChannelSort.MOST_VIEWED) },
            label = { Text(stringResource(R.string.channel_sort_most_viewed)) },
        )
    }
}

@Composable
private fun SectionSpinner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SectionError() {
    Text(
        text = stringResource(R.string.channel_section_error),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SectionEmpty(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun sectionMeta(viewCount: Long, createdAtEpochMs: Long?): String {
    val views = stringResource(R.string.views_count, formatViewerCount(viewCount))
    val date = formatRelativeDate(createdAtEpochMs)
    return if (date.isEmpty()) views else "$views · $date"
}

@Composable
private fun DurationChip(
    duration: String,
    modifier: Modifier = Modifier,
) {
    if (duration.isEmpty()) return
    Text(
        text = duration,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.75f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

// VOD row, like a YouTube channel's Videos list: thumbnail on the left,
// title + views · date on the right, and a ⋮ menu for the row's actions.
// Tapping the row itself opens the player, as before.
@Composable
private fun VodCard(
    video: ChannelVideo,
    onClick: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(150.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp)),
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // A live item inside the Videos list (duration 0, so no chip)
            // gets the red LIVE mark instead.
            if (video.isLive) {
                LiveBadge(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                )
            }
            DurationChip(
                duration = formatDurationMs(video.durationMs),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = sectionMeta(video.viewCount, video.createdAtEpochMs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = null,
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.channel_menu_watch)) },
                    onClick = {
                        menuOpen = false
                        onClick()
                    },
                )
            }
        }
    }
}

// Clip: half-width grid cell. Same 16:9 thumbnail and duration chip as a
// VOD, plus a small scissors mark — and the grid layout itself is what
// makes a clip read as a clip, the way Kick's Clips grid does.
@Composable
private fun ClipCard(
    clip: ChannelClip,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp)),
        ) {
            AsyncImage(
                model = clip.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Icon(
                imageVector = Icons.Filled.ContentCut,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(4.dp)
                    .size(14.dp),
            )
            DurationChip(
                duration = formatDurationSec(clip.durationSec),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = clip.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = sectionMeta(clip.viewCount, clip.createdAtEpochMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// The red LIVE mark, shared by the live hero and by a live item inside
// the Videos list.
@Composable
private fun LiveBadge(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.live_badge),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(LiveRed)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick),
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onError = { imageFailed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            LiveBadge(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
            )
            Text(
                text = stringResource(R.string.viewers_count, formatViewerCount(live.viewerCount)),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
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
                // How long the stream has been live, from the start instant
                // the API already provides.
                val liveFor = formatLiveDuration(live.startedAtEpochMs)
                if (liveFor.isNotEmpty()) {
                    append(" · ")
                    append(stringResource(R.string.live_for, liveFor))
                }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.channel_watch_live))
        }
    }
}

@Composable
private fun OfflineSection(onBrowseVideos: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.VideocamOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.channel_offline),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.channel_offline_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onBrowseVideos) {
                Text(text = stringResource(R.string.channel_browse_videos))
            }
        }
    }
}
