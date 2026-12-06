package com.reda.kickflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FollowDao {

    @Query("SELECT * FROM followed_channels ORDER BY followedAtEpochMs DESC")
    fun observeAll(): Flow<List<FollowedChannelEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM followed_channels WHERE slug = :slug)")
    fun isFollowed(slug: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(channel: FollowedChannelEntity)

    @Query("DELETE FROM followed_channels WHERE slug = :slug")
    suspend fun delete(slug: String)
}
