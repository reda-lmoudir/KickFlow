package com.reda.kickflow.data.repository

import com.reda.kickflow.data.local.LibraryDao
import com.reda.kickflow.data.local.LibraryItemEntity
import com.reda.kickflow.player.PlayerItem
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

// Positions under this are not worth resuming (or storing).
const val RESUME_MIN_MS = 10_000L

// Within this distance of the end a recording counts as finished.
const val RESUME_END_MARGIN_MS = 15_000L

// The position to store for playback progress: null when too early to matter,
// 0 when the end was reached (so the next watch starts from the beginning).
fun positionToStore(positionMs: Long, durationMs: Long): Long? = when {
    positionMs < RESUME_MIN_MS -> null
    durationMs > 0 && durationMs - positionMs < RESUME_END_MARGIN_MS -> 0L
    else -> positionMs
}

// Where to resume a recording from its stored position; null = start over.
fun resumePositionOrNull(storedMs: Long, durationMs: Long): Long? = when {
    storedMs < RESUME_MIN_MS -> null
    durationMs > 0 && storedMs >= durationMs - RESUME_END_MARGIN_MS -> null
    else -> storedMs
}

// Watch history and saved videos, one row per item (see LibraryItemEntity).
@Singleton
class LibraryRepository @Inject constructor(
    private val dao: LibraryDao,
) {
    fun history(): Flow<List<LibraryItemEntity>> = dao.observeHistory()

    fun saved(): Flow<List<LibraryItemEntity>> = dao.observeSaved()

    fun isSaved(id: String): Flow<Boolean> = dao.isSaved(id)

    // Puts the item at the top of the history (keeping it saved if it was) and
    // returns the position to resume from (0 for live or a fresh item).
    suspend fun recordWatch(item: PlayerItem, nowEpochMs: Long = System.currentTimeMillis()): Long {
        val existing = dao.get(item.slug)
        dao.upsert(
            LibraryItemEntity(
                id = item.slug,
                kind = item.kind.name,
                title = item.title,
                streamerName = item.streamerName,
                thumbnailUrl = item.thumbnailUrl,
                avatarUrl = item.streamerAvatarUrl,
                channelSlug = item.channelSlug ?: existing?.channelSlug,
                videoId = item.videoId ?: existing?.videoId,
                startTime = item.startTime ?: existing?.startTime,
                clipId = item.clipId ?: existing?.clipId,
                durationMs = item.durationMs.takeIf { it > 0 } ?: existing?.durationMs ?: 0L,
                positionMs = if (item.isLive) 0L else existing?.positionMs ?: 0L,
                lastWatchedAtEpochMs = nowEpochMs,
                savedAtEpochMs = existing?.savedAtEpochMs,
            ),
        )
        return if (item.isLive) 0L else existing?.positionMs ?: 0L
    }

    suspend fun updatePosition(id: String, positionMs: Long, durationMs: Long) =
        dao.updatePosition(id, positionMs, durationMs)

    suspend fun toggleSaved(id: String, nowEpochMs: Long = System.currentTimeMillis()) {
        val existing = dao.get(id) ?: return
        dao.upsert(
            existing.copy(
                savedAtEpochMs = if (existing.savedAtEpochMs == null) nowEpochMs else null,
            ),
        )
        dao.pruneOrphans()
    }

    suspend fun removeFromHistory(id: String) {
        dao.clearWatch(id)
        dao.pruneOrphans()
    }

    suspend fun clearHistory() {
        dao.clearAllWatch()
        dao.pruneOrphans()
    }
}
