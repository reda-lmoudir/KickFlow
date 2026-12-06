package com.reda.kickflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {

    @Query(
        "SELECT * FROM library_items WHERE lastWatchedAtEpochMs > 0 " +
            "ORDER BY lastWatchedAtEpochMs DESC LIMIT 100",
    )
    fun observeHistory(): Flow<List<LibraryItemEntity>>

    @Query(
        "SELECT * FROM library_items WHERE savedAtEpochMs IS NOT NULL " +
            "ORDER BY savedAtEpochMs DESC",
    )
    fun observeSaved(): Flow<List<LibraryItemEntity>>

    @Query("SELECT * FROM library_items WHERE id = :id")
    suspend fun get(id: String): LibraryItemEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM library_items WHERE id = :id AND savedAtEpochMs IS NOT NULL)")
    fun isSaved(id: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: LibraryItemEntity)

    // A duration of 0 means "unknown": the stored one is kept.
    @Query(
        "UPDATE library_items SET positionMs = :positionMs, " +
            "durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END " +
            "WHERE id = :id",
    )
    suspend fun updatePosition(id: String, positionMs: Long, durationMs: Long)

    @Query("UPDATE library_items SET lastWatchedAtEpochMs = 0, positionMs = 0 WHERE id = :id")
    suspend fun clearWatch(id: String)

    @Query("UPDATE library_items SET lastWatchedAtEpochMs = 0, positionMs = 0")
    suspend fun clearAllWatch()

    // Rows that are neither in the history nor saved carry no information.
    @Query("DELETE FROM library_items WHERE lastWatchedAtEpochMs = 0 AND savedAtEpochMs IS NULL")
    suspend fun pruneOrphans()
}
