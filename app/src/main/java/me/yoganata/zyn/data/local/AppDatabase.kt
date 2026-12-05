package me.yoganata.zyn.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Local Room database for Zyn. Stores favorites, history, playlists, offline
 * metadata, and on-device personalization statistics.
 */
@Database(
    entities = [
        FavoriteEntity::class,
        HistoryEntity::class,
        SongStatsEntity::class,
        HiddenRecommendationEntity::class,
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        OfflineSongEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun historyDao(): HistoryDao
    abstract fun songStatsDao(): SongStatsDao
    abstract fun hiddenRecommendationDao(): HiddenRecommendationDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun offlineDao(): OfflineDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Migration 1 → 2: adds the stats and negative-feedback tables.
         * Old history is backfilled as one play without duration data so
         * existing installs keep an initial signal without losing data.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `song_stats` (
                        `videoId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `thumbnailUrl` TEXT NOT NULL,
                        `durationSec` INTEGER NOT NULL,
                        `playCount` INTEGER NOT NULL,
                        `totalPlayedMs` INTEGER NOT NULL,
                        `completedCount` INTEGER NOT NULL,
                        `skipCount` INTEGER NOT NULL,
                        `firstPlayedAt` INTEGER NOT NULL,
                        `lastPlayedAt` INTEGER NOT NULL,
                        `lastSource` TEXT,
                        PRIMARY KEY(`videoId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_song_stats_artist` ON `song_stats` (`artist`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_song_stats_lastPlayedAt` ON `song_stats` (`lastPlayedAt`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hidden_recommendations` (
                        `type` TEXT NOT NULL,
                        `itemKey` TEXT NOT NULL,
                        `label` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`type`, `itemKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `song_stats`
                        (`videoId`, `title`, `artist`, `thumbnailUrl`, `durationSec`,
                         `playCount`, `totalPlayedMs`, `completedCount`, `skipCount`,
                         `firstPlayedAt`, `lastPlayedAt`, `lastSource`)
                    SELECT
                        `videoId`, `title`, `artist`, `thumbnailUrl`, `durationSec`,
                        1, 0, 0, 0, `playedAt`, `playedAt`, NULL
                    FROM `history`
                    """.trimIndent()
                )
            }
        }

        /** Returns the [AppDatabase] singleton in a thread-safe way. */
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "zyn_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
