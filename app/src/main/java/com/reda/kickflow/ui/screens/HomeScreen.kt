package com.reda.kickflow.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.reda.kickflow.R
import com.reda.kickflow.kick.models.Livestream
import com.reda.kickflow.ui.components.CategoryCard
import com.reda.kickflow.ui.theme.LiveRed
import com.reda.kickflow.ui.formatViewerCount

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
    onSeeAllClick: () -> Unit = {},
    onChannelClick: (String) -> Unit = {},
    onStreamClick: (String) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isFiltered = (uiState as? HomeUiState.Content)?.selectedCategoryId != null
    var showExitDialog by remember { mutableStateOf(false) }
    val activity = LocalContext.current as? android.app.Activity

    // While a category filter is applied, Back returns to the unfiltered Home feed
    // instead of exiting the app (Home is the start destination, so plain Back
    // would finish the activity even though the user just drilled into a category).
    BackHandler(enabled = isFiltered) {
        viewModel.selectCategory(null)
    }

    // On the unfiltered root Home screen, Back asks first instead of exiting
    // the app straight away.
    BackHandler(enabled = !isFiltered && uiState is HomeUiState.Content) {
        showExitDialog = true
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(text = stringResource(R.string.exit_dialog_title)) },
            text = { Text(text = stringResource(R.string.exit_dialog_message)) },
            confirmButton = {
                TextButton(onClick = { activity?.finish() }) {
                    Text(text = stringResource(R.string.exit_dialog_exit))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text(text = stringResource(R.string.exit_dialog_cancel))
                }
            },
        )
    }

    when (val state = uiState) {
        HomeUiState.Loading -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }

        is HomeUiState.Error -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.home_error_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.home_error_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = { viewModel.refresh() }) {
                    Text(text = stringResource(R.string.retry))
                }
            }
        }

        is HomeUiState.Content -> PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh() },
            modifier = modifier.fillMaxSize(),
        ) {
            if (state.feed.streams.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.home_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                CategoryCard(
                                    name = stringResource(R.string.category_all),
                                    viewersText = null,
                                    bannerUrl = null,
                                    selected = state.selectedCategoryId == null,
                                    onClick = { viewModel.selectCategory(null) },
                                    modifier = Modifier.width(120.dp),
                                    isAll = true,
                                )
                            }
                            items(state.feed.categories, key = { it.id }) { category ->
                                CategoryCard(
                                    name = category.name,
                                    viewersText = stringResource(
                                        R.string.viewers_count,
                                        formatViewerCount(category.viewers),
                                    ),
                                    bannerUrl = category.bannerUrl,
                                    selected = state.selectedCategoryId == category.id,
                                    onClick = { viewModel.selectCategory(category.id) },
                                    modifier = Modifier.width(120.dp),
                                )
                            }
                            item {
                                CategoryCard(
                                    name = stringResource(R.string.see_all),
                                    viewersText = null,
                                    bannerUrl = null,
                                    selected = false,
                                    onClick = onSeeAllClick,
                                    modifier = Modifier.width(120.dp),
                                    tileIcon = Icons.AutoMirrored.Filled.ArrowForward,
                                )
                            }
                        }
                    }
                    items(state.feed.streams, key = { it.id }) { stream ->
                        StreamCard(
                            stream = stream,
                            onChannelClick = { onChannelClick(stream.streamerSlug) },
                            onStreamClick = { onStreamClick(stream.streamerSlug) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamCard(
    stream: Livestream,
    onChannelClick: () -> Unit,
    onStreamClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onStreamClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
        ) {
            AsyncImage(
                model = stream.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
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
            if (stream.showViewerCount) {
                Text(
                    text = stringResource(R.string.viewers_count, formatViewerCount(stream.viewerCount)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            AsyncImage(
                model = stream.streamerAvatarUrl,
                contentDescription = stringResource(R.string.channel),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onChannelClick),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stream.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${stream.streamerName} · ${stream.categoryName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onChannelClick),
                )
            }
        }
    }
}
