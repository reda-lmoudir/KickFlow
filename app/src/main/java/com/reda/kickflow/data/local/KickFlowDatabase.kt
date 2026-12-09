package com.reda.kickflow.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FollowedChannelEntity::class,
        LibraryItemEntity::class,
        OfflineChatMessageEntity::class,
        OfflineChatWindowEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class KickFlowDatabase : RoomDatabase() {
    abstract fun followDao(): FollowDao
    abstract fun libraryDao(): LibraryDao
    abstract fun offlineChatDao(): OfflineChatDao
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

// v2 -> v3: stored replay chat for downloaded VODs (messages + the
// windows already fetched, so an interrupted chat download resumes).
val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `offline_chat_messages` (" +
                "`videoId` INTEGER NOT NULL, " +
                "`id` TEXT NOT NULL, " +
                "`createdAtEpochMs` INTEGER NOT NULL, " +
                "`username` TEXT NOT NULL, " +
                "`colorHex` TEXT, " +
                "`content` TEXT NOT NULL, " +
                "`badges` TEXT NOT NULL, " +
                "`replyToUsername` TEXT, " +
                "`replyToContent` TEXT, " +
                "PRIMARY KEY(`videoId`, `id`))",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_offline_chat_messages_videoId_createdAtEpochMs` " +
                "ON `offline_chat_messages` (`videoId`, `createdAtEpochMs`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `offline_chat_windows` (" +
                "`videoId` INTEGER NOT NULL, " +
                "`windowStartMs` INTEGER NOT NULL, " +
                "PRIMARY KEY(`videoId`, `windowStartMs`))",
        )
    }
}
