package me.yoganata.zyn.data.local

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import me.yoganata.zyn.data.model.ArtistPlayStat
import me.yoganata.zyn.data.model.PlayStat
import me.yoganata.zyn.data.model.Song

/** Room entity for the local favorite songs. */
@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationSec: Long,
    val addedAt: Long = System.currentTimeMillis()
)

/** Room entity for playback history (limited to 50 entries). */
@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationSec: Long,
    val playedAt: Long = System.currentTimeMillis()
)

/**
 * Local playback statistics per song. Unlike [HistoryEntity], which only keeps
 * the 50 most recent songs for display, this table stores long-term aggregates
 * for on-device personalization.
 */
@Entity(
    tableName = "song_stats",
    indices = [Index("artist"), Index("lastPlayedAt")]
)
data class SongStatsEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationSec: Long,
    val playCount: Int = 0,
    val totalPlayedMs: Long = 0L,
    val completedCount: Int = 0,
    val skipCount: Int = 0,
    val firstPlayedAt: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val lastSource: String? = null,
    @ColumnInfo(defaultValue = "0") val explicitPlayCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val radioPlayCount: Int = 0
)

/** Local negative feedback: a song or artist that should not be recommended again. */
@Entity(tableName = "hidden_recommendations", primaryKeys = ["type", "itemKey"])
data class HiddenRecommendationEntity(
    val type: String,
    val itemKey: String,
    val label: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/** Entry type in [HiddenRecommendationEntity]. */
object HiddenRecommendationType {
    const val SONG = "song"
    const val ARTIST = "artist"
}

/** Room entity for local playlist metadata. */
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val playlistId: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

/** Room entity for the song relation inside a local playlist. */
@Entity(tableName = "playlist_songs", primaryKeys = ["playlistId", "videoId"])
data class PlaylistSongEntity(
    val playlistId: Long,
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationSec: Long,
    val addedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val position: Int = 0
)

/** Room entity for songs downloaded to internal storage. */
@Entity(tableName = "offline_songs")
data class OfflineSongEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationSec: Long,
    val localPath: String,
    val savedAt: Long = System.currentTimeMillis()
)

/** An album saved to the library. The cover and title stay offline-visible. */
@Entity(tableName = "library_albums")
data class LibraryAlbumEntity(
    @PrimaryKey val browseId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val addedAt: Long = System.currentTimeMillis()
)

/** An artist followed in the library, with the square profile image. */
@Entity(tableName = "library_artists")
data class LibraryArtistEntity(
    @PrimaryKey val browseId: String,
    val name: String,
    val subtitle: String,
    val thumbnailUrl: String,
    val addedAt: Long = System.currentTimeMillis()
)

/** A pinned shortcut in the Collection hub; the target stays in its section. */
@Entity(tableName = "library_pins")
data class LibraryPinEntity(
    @PrimaryKey @ColumnInfo(name = "pinKey") val pinKey: String,
    val kind: String,
    val targetId: String,
    val pinnedAt: Long = System.currentTimeMillis()
)

/** A playlist together with its full song list. */
@Immutable
data class PlaylistWithSongs(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "playlistId",
        entityColumn = "playlistId"
    )
    val songs: List<PlaylistSongEntity>
)

fun FavoriteEntity.toSong(): Song = Song(videoId, title, artist, thumbnailUrl, durationSec)
fun HistoryEntity.toSong(): Song = Song(videoId, title, artist, thumbnailUrl, durationSec)

/** Playlist songs in the order the user arranged, not Room's row order. */
fun PlaylistWithSongs.orderedSongs(): List<PlaylistSongEntity> =
    songs.sortedWith(compareBy({ it.position }, { it.addedAt }))

fun PlaylistSongEntity.toSong(): Song = Song(videoId, title, artist, thumbnailUrl, durationSec)
fun OfflineSongEntity.toSong(): Song = Song(videoId, title, artist, thumbnailUrl, durationSec)
fun SongStatsEntity.toSong(): Song = Song(videoId, title, artist, thumbnailUrl, durationSec)

fun SongStatsEntity.toPlayStat(): PlayStat = PlayStat(
    song = toSong(),
    playCount = playCount,
    totalPlayedMs = totalPlayedMs,
    completedCount = completedCount,
    skipCount = skipCount,
    firstPlayedAt = firstPlayedAt,
    lastPlayedAt = lastPlayedAt,
    explicitPlayCount = explicitPlayCount,
    radioPlayCount = radioPlayCount
)

/** DAO for the `favorites` table. */
@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT videoId FROM favorites")
    fun observeIds(): Flow<List<String>>

    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    suspend fun getAll(): List<FavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    /** Backup restore: keep the row that is already on this device. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<FavoriteEntity>)

    @Query("DELETE FROM favorites WHERE videoId = :videoId")
    suspend fun delete(videoId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE videoId = :videoId)")
    suspend fun isFavorite(videoId: String): Boolean
}

/** DAO for the `history` table, limited to the 50 most recent songs. */
@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY playedAt DESC LIMIT 50")
    fun observeRecent(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history ORDER BY playedAt DESC")
    suspend fun getAll(): List<HistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: HistoryEntity)

    /** Backup restore: keep the row that is already on this device. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<HistoryEntity>)

    @Query("DELETE FROM history WHERE videoId NOT IN (SELECT videoId FROM history ORDER BY playedAt DESC LIMIT 50)")
    suspend fun trimOld()
}

/** Playback aggregate DAO for local personalization. */
@Dao
interface SongStatsDao {
    @Query("SELECT * FROM song_stats WHERE videoId = :videoId LIMIT 1")
    suspend fun get(videoId: String): SongStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SongStatsEntity)

    @Query("SELECT * FROM song_stats ORDER BY lastPlayedAt DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<SongStatsEntity>

    @Query("SELECT * FROM song_stats ORDER BY playCount DESC, totalPlayedMs DESC LIMIT :limit")
    suspend fun top(limit: Int): List<SongStatsEntity>

    /** Most-played songs whose last play is at or after [since]. */
    @Query(
        """
        SELECT * FROM song_stats
        WHERE lastPlayedAt >= :since
        ORDER BY playCount DESC, totalPlayedMs DESC
        LIMIT :limit
        """
    )
    suspend fun topSince(since: Long, limit: Int): List<SongStatsEntity>

    @Query("SELECT COALESCE(SUM(playCount), 0) FROM song_stats")
    suspend fun totalPlays(): Int

    @Query("SELECT COALESCE(SUM(totalPlayedMs), 0) FROM song_stats")
    suspend fun totalPlayedMs(): Long

    @Query("SELECT * FROM song_stats")
    suspend fun all(): List<SongStatsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SongStatsEntity>)

    @Query("SELECT COUNT(*) FROM song_stats WHERE playCount > 0")
    suspend fun playedSongCount(): Int

    @Query(
        """
        SELECT artist AS name,
               SUM(playCount) AS plays,
               SUM(totalPlayedMs) AS totalPlayedMs
        FROM song_stats
        WHERE playCount > 0
        GROUP BY artist
        ORDER BY plays DESC, totalPlayedMs DESC
        LIMIT :limit
        """
    )
    suspend fun topArtists(limit: Int): List<ArtistPlayStat>

    @Query("UPDATE song_stats SET totalPlayedMs = totalPlayedMs + :deltaMs WHERE videoId = :videoId")
    suspend fun addPlayedTime(videoId: String, deltaMs: Long)

    @Query(
        """
        UPDATE song_stats SET
            completedCount = completedCount + CASE WHEN :completed THEN 1 ELSE 0 END,
            skipCount = skipCount + CASE WHEN :skipped THEN 1 ELSE 0 END
        WHERE videoId = :videoId
        """
    )
    suspend fun addResult(videoId: String, completed: Boolean, skipped: Boolean)

    @Query("DELETE FROM song_stats")
    suspend fun clear()
}

/** DAO for local negative feedback. */
@Dao
interface HiddenRecommendationDao {
    @Query("SELECT * FROM hidden_recommendations ORDER BY createdAt DESC")
    suspend fun all(): List<HiddenRecommendationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: HiddenRecommendationEntity)

    @Query("DELETE FROM hidden_recommendations WHERE type = :type AND itemKey = :itemKey")
    suspend fun remove(type: String, itemKey: String)

    @Query("DELETE FROM hidden_recommendations")
    suspend fun clear()
}

/** DAO for local playlists and their contents. */
@Dao
interface PlaylistDao {
    @Transaction
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observeAllWithSongs(): Flow<List<PlaylistWithSongs>>

    @Transaction
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    suspend fun getAllWithSongs(): List<PlaylistWithSongs>

    @Query("SELECT * FROM playlists WHERE name = :name ORDER BY playlistId LIMIT 1")
    suspend fun findByName(name: String): PlaylistEntity?

    @Insert
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE playlistId = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun deletePlaylistSongs(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addSongToPlaylist(entry: PlaylistSongEntity)

    /** Backup restore: missing songs only, so existing order stays untouched. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addSongs(entries: List<PlaylistSongEntity>)

    /** Append position for a new song, so it lands at the end. */
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Query(
        "UPDATE playlist_songs SET position = :position WHERE playlistId = :playlistId AND videoId = :videoId"
    )
    suspend fun updatePosition(playlistId: Long, videoId: String, position: Int)

    @Query("UPDATE playlists SET name = :name WHERE playlistId = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun removeSongFromPlaylist(playlistId: Long, videoId: String)
}

/** DAO for the offline song index. */
@Dao
interface OfflineDao {
    @Query("SELECT * FROM offline_songs ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<OfflineSongEntity>>

    @Query("SELECT videoId FROM offline_songs")
    fun observeIds(): Flow<List<String>>

    @Query("SELECT localPath FROM offline_songs WHERE videoId = :videoId LIMIT 1")
    suspend fun getLocalPath(videoId: String): String?

    @Query("SELECT * FROM offline_songs ORDER BY savedAt DESC")
    suspend fun getAll(): List<OfflineSongEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: OfflineSongEntity)

    @Query("DELETE FROM offline_songs WHERE videoId = :videoId")
    suspend fun delete(videoId: String)

    @Query("DELETE FROM offline_songs")
    suspend fun deleteAll()
}

/** DAO for albums and artists saved to the library. */
@Dao
interface LibraryDao {
    @Query("SELECT * FROM library_albums ORDER BY addedAt DESC")
    fun observeAlbums(): Flow<List<LibraryAlbumEntity>>

    @Query("SELECT * FROM library_albums ORDER BY addedAt DESC")
    suspend fun getAllAlbums(): List<LibraryAlbumEntity>

    @Query("SELECT * FROM library_artists ORDER BY addedAt DESC")
    fun observeArtists(): Flow<List<LibraryArtistEntity>>

    @Query("SELECT * FROM library_artists ORDER BY addedAt DESC")
    suspend fun getAllArtists(): List<LibraryArtistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAlbum(entity: LibraryAlbumEntity)

    @Query("DELETE FROM library_albums WHERE browseId = :browseId")
    suspend fun removeAlbum(browseId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveArtist(entity: LibraryArtistEntity)

    @Query("DELETE FROM library_artists WHERE browseId = :browseId")
    suspend fun removeArtist(browseId: String)

    @Query("SELECT * FROM library_pins ORDER BY pinnedAt ASC, pinKey ASC")
    fun observePins(): Flow<List<LibraryPinEntity>>

    @Query("SELECT * FROM library_pins ORDER BY pinnedAt ASC, pinKey ASC")
    suspend fun getPins(): List<LibraryPinEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM library_pins WHERE pinKey = :pinKey)")
    suspend fun isPinned(pinKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun pin(entity: LibraryPinEntity)

    @Query("DELETE FROM library_pins WHERE pinKey = :pinKey")
    suspend fun unpin(pinKey: String)
}
