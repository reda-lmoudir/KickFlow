package com.reda.kickflow.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.reda.kickflow.player.PlaybackKind

// One row per watchable thing (live channel, VOD or clip), keyed by the
// player's item slug. The same row serves both lists of the Library:
// History (lastWatchedAtEpochMs > 0) and Saved (savedAtEpochMs != null).
@Entity(tableName = "library_items")
data class LibraryItemEntity(
    @PrimaryKey val id: String,
    // PlaybackKind name: LIVE, VOD or CLIP.
    val kind: String,
    val title: String,
    val streamerName: String,
    val thumbnailUrl: String?,
    val avatarUrl: String?,
    // Route params, to reopen the right destination.
    val channelSlug: String?,
    val videoId: Long?,
    val startTime: String?,
    val clipId: String?,
    val durationMs: Long,
    // Where to resume a VOD/clip; 0 when not started or finished.
    val positionMs: Long,
    // 0 = not in the history.
    val lastWatchedAtEpochMs: Long,
    // null = not saved.
    val savedAtEpochMs: Long?,
) {
    val playbackKind: PlaybackKind
        get() = runCatching { PlaybackKind.valueOf(kind) }.getOrDefault(PlaybackKind.VOD)
}
