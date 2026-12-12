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
        OfflineSongEntity::class,
        LibraryAlbumEntity::class,
        LibraryArtistEntity::class,
        LibraryPinEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun historyDao(): HistoryDao
    abstract fun songStatsDao(): SongStatsDao
    abstract fun hiddenRecommendationDao(): HiddenRecommendationDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun offlineDao(): OfflineDao
    abstract fun libraryDao(): LibraryDao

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

        /**
         * Migration 2 → 3: separates explicit plays from radio autoplay so
         * recommendation seeds never come from the radio chain. Existing rows
         * keep zero explicit plays; their history is not trusted as a signal.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `song_stats` ADD COLUMN `explicitPlayCount` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `song_stats` ADD COLUMN `radioPlayCount` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /**
         * Migration 3 → 4: gives playlist songs an explicit order so a
         * playlist can be dragged, sorted, and appended predictably. Existing
         * rows keep their old insertion order as the starting position.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `playlist_songs` ADD COLUMN `position` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    UPDATE `playlist_songs` SET `position` = (
                        SELECT COUNT(*) FROM `playlist_songs` AS p
                        WHERE p.`playlistId` = `playlist_songs`.`playlistId`
                          AND (
                              p.`addedAt` < `playlist_songs`.`addedAt`
                              OR (p.`addedAt` = `playlist_songs`.`addedAt`
                                  AND p.`videoId` < `playlist_songs`.`videoId`)
                          )
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Migration 4 → 5: adds the library tables for saved albums and
         * followed artists, so the Collection tab can list them offline.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `library_albums` (
                        `browseId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `thumbnailUrl` TEXT NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`browseId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `library_artists` (
                        `browseId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `thumbnailUrl` TEXT NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`browseId`)
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Migration 5 → 6: adds the pinned shortcuts shown at the top of the
         * Collection hub. The target stays in its normal library section.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `library_pins` (
                        `pinKey` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `targetId` TEXT NOT NULL,
                        `pinnedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`pinKey`)
                    )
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
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
