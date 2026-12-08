package com.reda.kickflow.ui

import kotlinx.serialization.Serializable

@Serializable
sealed interface Destination {
    @Serializable
    data object Home : Destination

    @Serializable
    data object Following : Destination

    @Serializable
    data object Search : Destination

    @Serializable
    data object Library : Destination

    @Serializable
    data object Settings : Destination

    @Serializable
    data object Notifications : Destination

    // Sign in to a Kick account (its followed channels fill the Following tab).
    @Serializable
    data object Login : Destination

    @Serializable
    data object Categories : Destination

    @Serializable
    data class Channel(val slug: String) : Destination

    @Serializable
    data class Player(val slug: String) : Destination

    // A past broadcast: videoId is the v2 numeric id, startTime its v2
    // start_time ("yyyy-MM-dd HH:mm:ss") — both are needed to find the web
    // video and its recording_url.
    @Serializable
    data class Vod(
        val channelSlug: String,
        val videoId: Long,
        val startTime: String,
    ) : Destination

    @Serializable
    data class Clip(val clipId: String) : Destination

    // A finished offline download, played from the device (id = the item slug).
    @Serializable
    data class Offline(val id: String) : Destination
}

val bottomTabs = listOf(
    Destination.Home,
    Destination.Following,
    Destination.Search,
    Destination.Library,
)
