package com.reda.kickflow.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [FollowedChannelEntity::class, LibraryItemEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class KickFlowDatabase : RoomDatabase() {
    abstract fun followDao(): FollowDao
    abstract fun libraryDao(): LibraryDao
}

// v1 -> v2: the Library (watch history + saved videos). Follows are untouched.
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `library_items` (" +
                "`id` TEXT NOT NULL, " +
                "`kind` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`streamerName` TEXT NOT NULL, " +
                "`thumbnailUrl` TEXT, " +
                "`avatarUrl` TEXT, " +
                "`channelSlug` TEXT, " +
                "`videoId` INTEGER, " +
                "`startTime` TEXT, " +
                "`clipId` TEXT, " +
                "`durationMs` INTEGER NOT NULL, " +
                "`positionMs` INTEGER NOT NULL, " +
                "`lastWatchedAtEpochMs` INTEGER NOT NULL, " +
                "`savedAtEpochMs` INTEGER, " +
                "PRIMARY KEY(`id`))",
        )
    }
}
