package com.reda.kickflow.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reda.kickflow.R
import com.reda.kickflow.player.PlaybackKind
import com.reda.kickflow.player.PlayerItem
import com.reda.kickflow.player.PlayerManager
import com.reda.kickflow.player.PlayerState
import com.reda.kickflow.ui.components.MiniPlayer
import com.reda.kickflow.ui.screens.CategoriesScreen
import com.reda.kickflow.ui.screens.ChannelScreen
import com.reda.kickflow.ui.screens.FollowingScreen
import com.reda.kickflow.ui.screens.LoginScreen
import com.reda.kickflow.ui.screens.HomeScreen
import com.reda.kickflow.ui.screens.HomeViewModel
import com.reda.kickflow.ui.screens.LibraryScreen
import com.reda.kickflow.ui.screens.NotificationsScreen
import com.reda.kickflow.ui.screens.PlayerScreen
import com.reda.kickflow.ui.screens.SearchScreen
import com.reda.kickflow.ui.screens.SettingsScreen

private data class Tab(
    val destination: Destination,
    val labelRes: Int,
    val icon: ImageVector,
)

private val tabs = listOf(
    Tab(Destination.Home, R.string.tab_home, Icons.Filled.Home),
    Tab(Destination.Following, R.string.tab_following, Icons.Filled.Group),
    Tab(Destination.Search, R.string.tab_search, Icons.Filled.Search),
    Tab(Destination.Library, R.string.tab_library, Icons.Filled.VideoLibrary),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KickFlowApp(playerManager: PlayerManager) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTab = tabs.any { tab ->
        currentDestination?.hierarchy?.any { it.hasRoute(tab.destination::class) } == true
    }
    // The bottom bar also shows on a channel page (like YouTube), so the
    // user can jump to another tab without going back first. It stays
    // hidden on the player screens and on the other detail screens.
    val showBottomBar = isTab ||
        currentDestination?.hasRoute(Destination.Channel::class) == true
    val playerState by playerManager.state.collectAsStateWithLifecycle()
    val onPlayerScreen = currentDestination?.hasRoute(Destination.Player::class) == true ||
        currentDestination?.hasRoute(Destination.Vod::class) == true ||
        currentDestination?.hasRoute(Destination.Clip::class) == true ||
        currentDestination?.hasRoute(Destination.Offline::class) == true
    val miniPlayerItem = when (val state = playerState) {
        is PlayerState.Loading -> state.item
        is PlayerState.Ready -> state.item
        else -> null
    }
    val showMiniPlayer = miniPlayerItem != null && !onPlayerScreen
    // The mini-player reopens whatever is playing: live, VOD or clip.
    val openPlayer: (PlayerItem) -> Unit = { item ->
        when (item.kind) {
            PlaybackKind.LIVE -> navController.navigate(Destination.Player(item.slug)) {
                launchSingleTop = true
            }
            PlaybackKind.VOD -> navController.navigate(
                Destination.Vod(
                    channelSlug = item.channelSlug.orEmpty(),
                    videoId = item.videoId ?: 0L,
                    startTime = item.startTime.orEmpty(),
                ),
            ) { launchSingleTop = true }
            PlaybackKind.CLIP -> navController.navigate(
                Destination.Clip(clipId = item.clipId.orEmpty()),
            ) { launchSingleTop = true }
        }
    }

    Scaffold(
        topBar = {
            when {
                currentDestination?.hasRoute(Destination.Home::class) == true -> {
                    TopAppBar(
                        title = { Text(stringResource(R.string.app_name)) },
                        actions = {
                            IconButton(onClick = {
                                navController.navigate(Destination.Search) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = stringResource(R.string.tab_search),
                                )
                            }
                            IconButton(onClick = { navController.navigate(Destination.Notifications) }) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = stringResource(R.string.notifications),
                                )
                            }
                            IconButton(onClick = { navController.navigate(Destination.Settings) }) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = stringResource(R.string.settings),
                                )
                            }
                        },
                    )
                }
                currentDestination?.hasRoute(Destination.Following::class) == true -> {
                    TopAppBar(title = { Text(stringResource(R.string.tab_following)) })
                }
                currentDestination?.hasRoute(Destination.Search::class) == true -> {
                    TopAppBar(title = { Text(stringResource(R.string.tab_search)) })
                }
                currentDestination?.hasRoute(Destination.Library::class) == true -> {
                    TopAppBar(title = { Text(stringResource(R.string.tab_library)) })
                }
                currentDestination?.hasRoute(Destination.Categories::class) == true -> {
                    TopAppBar(
                        title = { Text(stringResource(R.string.categories)) },
                        navigationIcon = {
                            IconButton(onClick = { navController.navigateUp() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.navigate_back),
                                )
                            }
                        },
                    )
                }
                currentDestination?.hasRoute(Destination.Channel::class) == true -> {
                    TopAppBar(
                        title = {
                            val slug = remember(backStackEntry) {
                                runCatching { backStackEntry?.toRoute<Destination.Channel>()?.slug }
                                    .getOrNull()
                            }
                            Text(slug ?: stringResource(R.string.channel))
                        },
                        navigationIcon = {
                            IconButton(onClick = { navController.navigateUp() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.navigate_back),
                                )
                            }
                        },
                    )
                }
                currentDestination?.hasRoute(Destination.Notifications::class) == true -> {
                    TopAppBar(
                        title = { Text(stringResource(R.string.notifications)) },
                        navigationIcon = {
                            IconButton(onClick = { navController.navigateUp() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.navigate_back),
                                )
                            }
                        },
                    )
                }
                currentDestination?.hasRoute(Destination.Login::class) == true -> {
                    TopAppBar(
                        title = { Text(stringResource(R.string.sign_in)) },
                        navigationIcon = {
                            IconButton(onClick = { navController.navigateUp() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.navigate_back),
                                )
                            }
                        },
                    )
                }
                currentDestination?.hasRoute(Destination.Settings::class) == true -> {
                    TopAppBar(
                        title = { Text(stringResource(R.string.settings)) },
                        navigationIcon = {
                            IconButton(onClick = { navController.navigateUp() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.navigate_back),
                                )
                            }
                        },
                    )
                }
            }
        },
        bottomBar = {
            Column {
                if (showMiniPlayer) {
                    MiniPlayer(
                        item = miniPlayerItem!!,
                        isPlaying = (playerState as? PlayerState.Ready)?.isPlaying == true,
                        onClick = { openPlayer(miniPlayerItem) },
                        onTogglePlay = { playerManager.togglePlay() },
                        onClose = { playerManager.stop() },
                    )
                }
                if (showBottomBar) {
                    NavigationBar {
                        for (tab in tabs) {
                            val selected = currentDestination?.hierarchy
                                ?.any { it.hasRoute(tab.destination::class) } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.destination) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(stringResource(tab.labelRes)) },
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        // From under the player, the channel avatar/name opens its channel:
        // reveal the channel page underneath when it is directly below the
        // player, otherwise push a new channel page.
        val openChannelFromPlayer: (String) -> Unit = { slug ->
            val belowIsChannel = navController.previousBackStackEntry
                ?.destination?.hasRoute(Destination.Channel::class) == true
            if (belowIsChannel) {
                navController.navigateUp()
            } else {
                navController.navigate(Destination.Channel(slug))
            }
        }
        NavHost(
            navController = navController,
            startDestination = Destination.Home,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable<Destination.Home> {
                HomeScreen(
                    onSeeAllClick = { navController.navigate(Destination.Categories) },
                    onChannelClick = { slug -> navController.navigate(Destination.Channel(slug)) },
                    onStreamClick = { slug -> navController.navigate(Destination.Player(slug)) },
                )
            }
            composable<Destination.Categories> {
                // Share Home's ViewModel so picking a category filters the feed directly.
                val homeEntry = remember(navController) {
                    navController.getBackStackEntry(Destination.Home)
                }
                val homeViewModel: HomeViewModel = hiltViewModel(homeEntry)
                CategoriesScreen(
                    onCategorySelected = { categoryId ->
                        homeViewModel.selectCategory(categoryId)
                        navController.popBackStack()
                    },
                )
            }
            composable<Destination.Following> {
                FollowingScreen(
                    onChannelClick = { slug -> navController.navigate(Destination.Channel(slug)) },
                    onSignInClick = { navController.navigate(Destination.Login) },
                )
            }
            composable<Destination.Channel> {
                // The channel slug, captured at composition time: the VOD tap
                // pops this page before navigating, so reading the back-stack
                // entry inside the tap handler would see the page underneath
                // (Home, no slug) and toRoute would throw — that crash is
                // what Reda hit when opening a VOD.
                val channelSlug = remember(backStackEntry) {
                    runCatching { backStackEntry?.toRoute<Destination.Channel>()?.slug }
                        .getOrNull().orEmpty()
                }
                ChannelScreen(
                    // Keep the channel page on the stack so the player opens
                    // on top of it: Home -> Channel -> Player, and one Back
                    // press from the player returns to the channel.
                    onLiveClick = { slug ->
                        navController.navigate(Destination.Player(slug))
                    },
                    onVideoClick = { video ->
                        navController.navigate(
                            Destination.Vod(
                                channelSlug = channelSlug,
                                videoId = video.id,
                                startTime = video.startTime.orEmpty(),
                            ),
                        )
                    },
                    onClipClick = { clip ->
                        navController.navigate(Destination.Clip(clip.id))
                    },
                )
            }
            composable<Destination.Player> {
                PlayerScreen(
                    onMinimize = { navController.navigateUp() },
                    onChannelClick = { slug -> openChannelFromPlayer(slug) },
                )
            }
            composable<Destination.Vod> {
                PlayerScreen(
                    onMinimize = { navController.navigateUp() },
                    onChannelClick = { slug -> openChannelFromPlayer(slug) },
                )
            }
            composable<Destination.Clip> {
                PlayerScreen(
                    onMinimize = { navController.navigateUp() },
                    onChannelClick = { slug -> openChannelFromPlayer(slug) },
                )
            }
            composable<Destination.Offline> {
                PlayerScreen(
                    onMinimize = { navController.navigateUp() },
                    onChannelClick = { slug -> openChannelFromPlayer(slug) },
                )
            }
            composable<Destination.Search> {
                SearchScreen(
                    onChannelClick = { slug -> navController.navigate(Destination.Channel(slug)) },
                )
            }
            composable<Destination.Library> {
                LibraryScreen(
                    onItemClick = { item ->
                        when (item.playbackKind) {
                            PlaybackKind.LIVE ->
                                navController.navigate(Destination.Player(item.channelSlug ?: item.id))
                            PlaybackKind.VOD -> {
                                val channelSlug = item.channelSlug
                                val videoId = item.videoId
                                if (channelSlug != null && videoId != null) {
                                    navController.navigate(
                                        Destination.Vod(channelSlug, videoId, item.startTime.orEmpty()),
                                    )
                                }
                            }
                            PlaybackKind.CLIP -> item.clipId?.let {
                                navController.navigate(Destination.Clip(it))
                            }
                        }
                    },
                    onOfflineClick = { id -> navController.navigate(Destination.Offline(id)) },
                )
            }
            composable<Destination.Notifications> { NotificationsScreen() }
            composable<Destination.Settings> {
                SettingsScreen(
                    onSignInClick = { navController.navigate(Destination.Login) },
                )
            }
            composable<Destination.Login> {
                LoginScreen(onSignedIn = { navController.navigateUp() })
            }
        }
    }
}
