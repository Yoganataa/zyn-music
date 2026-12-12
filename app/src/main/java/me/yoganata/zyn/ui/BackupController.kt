package me.yoganata.zyn.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.yoganata.zyn.R
import me.yoganata.zyn.data.backup.BackupJson
import me.yoganata.zyn.data.backup.BackupPin
import me.yoganata.zyn.data.backup.BackupPlaylist
import me.yoganata.zyn.data.backup.BackupSnapshot
import me.yoganata.zyn.data.local.AppDatabase
import me.yoganata.zyn.data.local.LibraryPinEntity
import me.yoganata.zyn.data.local.LibraryPins
import me.yoganata.zyn.data.local.PlaylistEntity
import me.yoganata.zyn.data.local.SongStatsEntity
import me.yoganata.zyn.data.local.orderedSongs
import me.yoganata.zyn.data.local.toSong

/**
 * Exports the local library to one JSON file and merges a backup back in.
 * Restoring never deletes: favorites, history, stats, albums, and artists keep
 * the row already on the device, and a playlist with the same name only gains
 * the songs it is missing. A restore therefore runs twice without duplicates.
 */
class BackupController(
    private val context: Context,
    private val database: AppDatabase,
    private val scope: CoroutineScope,
    private val onStatus: (UiMessage) -> Unit
) {

    @Suppress("TooGenericExceptionCaught")
    fun export(uri: Uri) {
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    database.withTransaction { BackupJson.encode(readSnapshot()) }
                }
                withContext(Dispatchers.IO) { write(uri, text) }
                onStatus(UiMessage(R.string.backup_export_done))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Any read, encode, or file-system failure must reach the user
                // as one failed export instead of crashing the settings screen.
                Log.w(TAG, "Backup export failed", e)
                onStatus(UiMessage(R.string.backup_export_failed))
            }
        }
    }

    @Suppress("TooGenericExceptionCaught")
    fun restore(uri: Uri) {
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) { read(uri) }
                val snapshot = withContext(Dispatchers.IO) { BackupJson.decode(text) }
                val result = withContext(Dispatchers.IO) {
                    database.withTransaction { merge(snapshot) }
                }
                onStatus(
                    UiMessage(
                        R.string.backup_restore_done,
                        listOf(result.songs, result.playlists)
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A wrong file, a malformed row, or a cancelled document stream
                // is a failed restore, never a crash.
                Log.w(TAG, "Backup restore failed", e)
                onStatus(UiMessage(R.string.backup_restore_failed))
            }
        }
    }

    private suspend fun readSnapshot(): BackupSnapshot {
        val playlists = database.playlistDao().getAllWithSongs()
        val playlistNamesById = playlists.associate { it.playlist.playlistId to it.playlist.name }
        val pins = database.libraryDao().getPins().mapNotNull { pin ->
            val target = when (pin.kind) {
                LibraryPins.PLAYLIST ->
                    playlistNamesById[pin.targetId.toLongOrNull()] ?: return@mapNotNull null
                LibraryPins.ALBUM, LibraryPins.ARTIST -> pin.targetId
                else -> return@mapNotNull null
            }
            BackupPin(kind = pin.kind, target = target, pinnedAt = pin.pinnedAt)
        }
        return BackupSnapshot(
            favorites = database.favoriteDao().getAll(),
            history = database.historyDao().getAll(),
            stats = database.songStatsDao().all(),
            hidden = database.hiddenRecommendationDao().all(),
            playlists = playlists.map { playlist ->
                BackupPlaylist(
                    name = playlist.playlist.name,
                    createdAt = playlist.playlist.createdAt,
                    songs = playlist.orderedSongs()
                )
            },
            albums = database.libraryDao().getAllAlbums(),
            artists = database.libraryDao().getAllArtists(),
            pins = pins
        )
    }

    private fun write(uri: Uri, text: String) {
        val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("Cannot open the backup file for writing")
        stream.bufferedWriter().use { it.write(text) }
    }

    private fun read(uri: Uri): String {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Cannot open the backup file for reading")
        return stream.bufferedReader().use { it.readText() }
    }

    private suspend fun merge(snapshot: BackupSnapshot): MergeResult {
        val favoriteDao = database.favoriteDao()
        val currentFavorites = favoriteDao.getAll().mapTo(HashSet()) { it.videoId }
        val newFavorites = snapshot.favorites
            .distinctBy { it.videoId }
            .filter { it.videoId !in currentFavorites }
        if (newFavorites.isNotEmpty()) favoriteDao.insertAll(newFavorites)

        val historyDao = database.historyDao()
        val currentHistory = historyDao.getAll().mapTo(HashSet()) { it.videoId }
        val newHistory = snapshot.history
            .distinctBy { it.videoId }
            .filter { it.videoId !in currentHistory }
        if (newHistory.isNotEmpty()) {
            historyDao.insertAll(newHistory)
            historyDao.trimOld()
        }

        val statsDao = database.songStatsDao()
        val currentStats = statsDao.all().associateBy { it.videoId }
        val mergedStats = snapshot.stats.mapNotNull { incoming ->
            val current = currentStats[incoming.videoId]
            if (current == null) incoming else mergeStat(current, incoming).takeIf { it != current }
        }
        if (mergedStats.isNotEmpty()) statsDao.upsertAll(mergedStats)

        val hiddenDao = database.hiddenRecommendationDao()
        snapshot.hidden.forEach { hiddenDao.insert(it) }

        var newPlaylistSongs = 0
        var newPlaylists = 0
        val playlistDao = database.playlistDao()
        val playlistsByName = playlistDao.getAllWithSongs().associateBy { it.playlist.name }
        val playlistIdsByName = playlistsByName
            .mapValues { it.value.playlist.playlistId }
            .toMutableMap()
        snapshot.playlists.forEach { backup ->
            val existing = playlistsByName[backup.name]
            if (existing == null) {
                val playlistId = playlistDao.createPlaylist(
                    PlaylistEntity(
                        name = backup.name,
                        createdAt = backup.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
                playlistIdsByName[backup.name] = playlistId
                val songs = backup.songs
                    .distinctBy { it.videoId }
                    .mapIndexed { index, song ->
                        song.copy(playlistId = playlistId, position = index)
                    }
                if (songs.isNotEmpty()) {
                    playlistDao.addSongs(songs)
                    newPlaylistSongs += songs.size
                }
                newPlaylists++
            } else {
                val existingIds = existing.songs.mapTo(HashSet()) { it.videoId }
                var position = (existing.songs.maxOfOrNull { it.position } ?: -1) + 1
                val additions = backup.songs
                    .distinctBy { it.videoId }
                    .filter { it.videoId !in existingIds }
                    .map { song ->
                        song.copy(
                            playlistId = existing.playlist.playlistId,
                            position = position++
                        )
                    }
                if (additions.isNotEmpty()) {
                    playlistDao.addSongs(additions)
                    newPlaylistSongs += additions.size
                }
            }
        }

        mergeLibrary(snapshot, playlistIdsByName)

        return MergeResult(
            songs = newFavorites.size + newHistory.size + newPlaylistSongs,
            playlists = newPlaylists
        )
    }

    /** Adds missing saved albums and artists, then the pins that still resolve. */
    private suspend fun mergeLibrary(
        snapshot: BackupSnapshot,
        playlistIdsByName: Map<String, Long>
    ) {
        val libraryDao = database.libraryDao()
        val albumIds = libraryDao.getAllAlbums().mapTo(HashSet()) { it.browseId }
        snapshot.albums
            .filter { it.browseId !in albumIds }
            .forEach { album ->
                libraryDao.saveAlbum(album)
                albumIds += album.browseId
            }
        val artistIds = libraryDao.getAllArtists().mapTo(HashSet()) { it.browseId }
        snapshot.artists
            .filter { it.browseId !in artistIds }
            .forEach { artist ->
                libraryDao.saveArtist(artist)
                artistIds += artist.browseId
            }

        val pinnedKeys = libraryDao.getPins().mapTo(HashSet(), LibraryPinEntity::pinKey)
        snapshot.pins.forEach { backup ->
            val pin = when (backup.kind) {
                LibraryPins.PLAYLIST -> {
                    val playlistId = playlistIdsByName[backup.target] ?: return@forEach
                    LibraryPinEntity(
                        pinKey = LibraryPins.playlistKey(playlistId),
                        kind = backup.kind,
                        targetId = playlistId.toString(),
                        pinnedAt = backup.pinnedAt
                    )
                }
                LibraryPins.ALBUM -> {
                    if (backup.target !in albumIds) return@forEach
                    LibraryPinEntity(
                        pinKey = LibraryPins.albumKey(backup.target),
                        kind = backup.kind,
                        targetId = backup.target,
                        pinnedAt = backup.pinnedAt
                    )
                }
                LibraryPins.ARTIST -> {
                    if (backup.target !in artistIds) return@forEach
                    LibraryPinEntity(
                        pinKey = LibraryPins.artistKey(backup.target),
                        kind = backup.kind,
                        targetId = backup.target,
                        pinnedAt = backup.pinnedAt
                    )
                }
                else -> return@forEach
            }
            if (pin.pinKey !in pinnedKeys) {
                libraryDao.pin(pin)
                pinnedKeys += pin.pinKey
            }
        }
    }

    /** Long-term aggregates merge by maximum so a repeated restore is idempotent. */
    private fun mergeStat(current: SongStatsEntity, incoming: SongStatsEntity): SongStatsEntity =
        current.copy(
            playCount = maxOf(current.playCount, incoming.playCount),
            totalPlayedMs = maxOf(current.totalPlayedMs, incoming.totalPlayedMs),
            completedCount = maxOf(current.completedCount, incoming.completedCount),
            skipCount = maxOf(current.skipCount, incoming.skipCount),
            firstPlayedAt = minPositive(current.firstPlayedAt, incoming.firstPlayedAt),
            lastPlayedAt = maxOf(current.lastPlayedAt, incoming.lastPlayedAt),
            lastSource = if (incoming.lastPlayedAt >= current.lastPlayedAt) {
                incoming.lastSource
            } else {
                current.lastSource
            },
            explicitPlayCount = maxOf(current.explicitPlayCount, incoming.explicitPlayCount),
            radioPlayCount = maxOf(current.radioPlayCount, incoming.radioPlayCount)
        )

    private fun minPositive(first: Long, second: Long): Long = when {
        first <= 0L -> second
        second <= 0L -> first
        else -> minOf(first, second)
    }

    private data class MergeResult(val songs: Int, val playlists: Int)

    private companion object {
        const val TAG = "Zyn"
    }
}
