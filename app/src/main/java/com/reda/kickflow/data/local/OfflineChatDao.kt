package com.reda.kickflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface OfflineChatDao {

    // INSERT OR IGNORE: a resumed download re-fetches a window whose
    // messages are already stored, and the duplicates are dropped.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessages(messages: List<OfflineChatMessageEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWindow(window: OfflineChatWindowEntity)

    @Query("SELECT windowStartMs FROM offline_chat_windows WHERE videoId = :videoId")
    suspend fun completedWindows(videoId: Long): List<Long>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM offline_chat_windows " +
            "WHERE videoId = :videoId AND windowStartMs = :windowStartMs)",
    )
    suspend fun isWindowDone(videoId: Long, windowStartMs: Long): Boolean

    @Query(
        "SELECT * FROM offline_chat_messages " +
            "WHERE videoId = :videoId AND createdAtEpochMs >= :fromMs AND createdAtEpochMs < :toMs " +
            "ORDER BY createdAtEpochMs ASC, id ASC",
    )
    suspend fun messagesInWindow(
        videoId: Long,
        fromMs: Long,
        toMs: Long,
    ): List<OfflineChatMessageEntity>

    @Query("SELECT COUNT(*) FROM offline_chat_messages WHERE videoId = :videoId")
    suspend fun messageCount(videoId: Long): Int

    @Query("DELETE FROM offline_chat_messages WHERE videoId = :videoId")
    suspend fun deleteMessages(videoId: Long)

    @Query("DELETE FROM offline_chat_windows WHERE videoId = :videoId")
    suspend fun deleteWindows(videoId: Long)
}
