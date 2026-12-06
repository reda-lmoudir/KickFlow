package com.reda.kickflow.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "followed_channels")
data class FollowedChannelEntity(
    @PrimaryKey val slug: String,
    val channelId: Long,
    val displayName: String,
    val avatarUrl: String?,
    val followedAtEpochMs: Long,
)
