package me.yoganata.zyn.data.backup

import me.yoganata.zyn.data.local.FavoriteEntity
import me.yoganata.zyn.data.local.HiddenRecommendationEntity
import me.yoganata.zyn.data.local.HistoryEntity
import me.yoganata.zyn.data.local.LibraryAlbumEntity
import me.yoganata.zyn.data.local.LibraryArtistEntity
import me.yoganata.zyn.data.local.LibraryPins
import me.yoganata.zyn.data.local.PlaylistSongEntity
import me.yoganata.zyn.data.local.SongJson
import me.yoganata.zyn.data.local.SongStatsEntity
import me.yoganata.zyn.data.local.toSong
import org.json.JSONArray
import org.json.JSONObject

/** One playlist inside a backup. Playlist ids are local, so songs follow the name. */
internal data class BackupPlaylist(
    val name: String,
    val createdAt: Long,
    val songs: List<PlaylistSongEntity>
)

/**
 * One pinned shortcut. Playlist targets are names because local ids change on
 * restore; albums and artists keep their browse id.
 */
internal data class BackupPin(
    val kind: String,
    val target: String,
    val pinnedAt: Long
)

/** Everything a backup file carries; offline audio stays on the device. */
internal data class BackupSnapshot(
    val favorites: List<FavoriteEntity>,
    val history: List<HistoryEntity>,
    val stats: List<SongStatsEntity>,
    val hidden: List<HiddenRecommendationEntity>,
    val playlists: List<BackupPlaylist>,
    val albums: List<LibraryAlbumEntity>,
    val artists: List<LibraryArtistEntity>,
    val pins: List<BackupPin> = emptyList()
)

/**
 * Reads and writes the local backup file with `org.json`, like the queue
 * snapshot, so the feature adds no dependency. Only [FORMAT] 1 is accepted.
 */
internal object BackupJson {

    const val APP = "zyn"
    const val FORMAT = 1

    fun encode(snapshot: BackupSnapshot): String = JSONObject().apply {
        put("app", APP)
        put("format", FORMAT)
        put("exportedAt", System.currentTimeMillis())
        put("favorites", JSONArray().apply {
            snapshot.favorites.forEach { favorite ->
                put(SongJson.toJson(favorite.toSong()).put("addedAt", favorite.addedAt))
            }
        })
        put("history", JSONArray().apply {
            snapshot.history.forEach { entry ->
                put(SongJson.toJson(entry.toSong()).put("playedAt", entry.playedAt))
            }
        })
        put("stats", JSONArray().apply {
            snapshot.stats.forEach { stat -> put(encodeStat(stat)) }
        })
        put("hidden", JSONArray().apply {
            snapshot.hidden.forEach { hidden ->
                put(
                    JSONObject()
                        .put("type", hidden.type)
                        .put("itemKey", hidden.itemKey)
                        .put("label", hidden.label ?: JSONObject.NULL)
                        .put("createdAt", hidden.createdAt)
                )
            }
        })
        put("playlists", JSONArray().apply {
            snapshot.playlists.forEach { playlist ->
                put(
                    JSONObject()
                        .put("name", playlist.name)
                        .put("createdAt", playlist.createdAt)
                        .put("songs", JSONArray().apply {
                            playlist.songs.forEach { song ->
                                put(SongJson.toJson(song.toSong()).put("addedAt", song.addedAt))
                            }
                        })
                )
            }
        })
        put("albums", JSONArray().apply {
            snapshot.albums.forEach { album ->
                put(
                    JSONObject()
                        .put("browseId", album.browseId)
                        .put("title", album.title)
                        .put("artist", album.artist)
                        .put("thumbnailUrl", album.thumbnailUrl)
                        .put("addedAt", album.addedAt)
                )
            }
        })
        put("artists", JSONArray().apply {
            snapshot.artists.forEach { artist ->
                put(
                    JSONObject()
                        .put("browseId", artist.browseId)
                        .put("name", artist.name)
                        .put("subtitle", artist.subtitle)
                        .put("thumbnailUrl", artist.thumbnailUrl)
                        .put("addedAt", artist.addedAt)
                )
            }
        })
        put("pins", JSONArray().apply {
            snapshot.pins.forEach { pin ->
                put(
                    JSONObject()
                        .put("kind", pin.kind)
                        .put("target", pin.target)
                        .put("pinnedAt", pin.pinnedAt)
                )
            }
        })
    }.toString()

    fun decode(text: String): BackupSnapshot {
        val root = JSONObject(text)
        require(root.optString("app") == APP) { "Not a Zyn backup" }
        require(root.optInt("format", 0) == FORMAT) { "Unsupported backup format" }

        val favorites = root.optJSONArray("favorites").mapObjects { json ->
            val song = SongJson.fromJson(json) ?: return@mapObjects null
            FavoriteEntity(
                videoId = song.videoId,
                title = song.title,
                artist = song.artist,
                thumbnailUrl = song.thumbnailUrl,
                durationSec = song.durationSec,
                addedAt = json.optLong("addedAt", 0L)
            )
        }
        val history = root.optJSONArray("history").mapObjects { json ->
            val song = SongJson.fromJson(json) ?: return@mapObjects null
            HistoryEntity(
                videoId = song.videoId,
                title = song.title,
                artist = song.artist,
                thumbnailUrl = song.thumbnailUrl,
                durationSec = song.durationSec,
                playedAt = json.optLong("playedAt", 0L)
            )
        }
        val stats = root.optJSONArray("stats").mapObjects { json ->
            val song = SongJson.fromJson(json) ?: return@mapObjects null
            SongStatsEntity(
                videoId = song.videoId,
                title = song.title,
                artist = song.artist,
                thumbnailUrl = song.thumbnailUrl,
                durationSec = song.durationSec,
                playCount = json.optInt("playCount", 0),
                totalPlayedMs = json.optLong("totalPlayedMs", 0L),
                completedCount = json.optInt("completedCount", 0),
                skipCount = json.optInt("skipCount", 0),
                firstPlayedAt = json.optLong("firstPlayedAt", 0L),
                lastPlayedAt = json.optLong("lastPlayedAt", 0L),
                lastSource = if (json.isNull("lastSource")) null else json.optString("lastSource"),
                explicitPlayCount = json.optInt("explicitPlayCount", 0),
                radioPlayCount = json.optInt("radioPlayCount", 0)
            )
        }
        val hidden = root.optJSONArray("hidden").mapObjects { json ->
            val type = json.optString("type").trim()
            val itemKey = json.optString("itemKey").trim()
            if (type.isEmpty() || itemKey.isEmpty()) return@mapObjects null
            HiddenRecommendationEntity(
                type = type,
                itemKey = itemKey,
                label = if (json.isNull("label")) null else json.optString("label"),
                createdAt = json.optLong("createdAt", 0L)
            )
        }
        val playlists = root.optJSONArray("playlists").mapObjects { json ->
            val name = json.optString("name").trim()
            if (name.isEmpty()) return@mapObjects null
            BackupPlaylist(
                name = name,
                createdAt = json.optLong("createdAt", 0L),
                songs = json.optJSONArray("songs").mapObjects { songJson ->
                    SongJson.fromJson(songJson)?.let { song ->
                        PlaylistSongEntity(
                            playlistId = 0L,
                            videoId = song.videoId,
                            title = song.title,
                            artist = song.artist,
                            thumbnailUrl = song.thumbnailUrl,
                            durationSec = song.durationSec,
                            addedAt = songJson.optLong("addedAt", 0L)
                        )
                    }
                }
            )
        }
        val albums = root.optJSONArray("albums").mapObjects { json ->
            val browseId = json.optString("browseId").trim()
            val title = json.optString("title").trim()
            if (browseId.isEmpty() || title.isEmpty()) return@mapObjects null
            LibraryAlbumEntity(
                browseId = browseId,
                title = title,
                artist = json.optString("artist"),
                thumbnailUrl = json.optString("thumbnailUrl"),
                addedAt = json.optLong("addedAt", 0L)
            )
        }
        val artists = root.optJSONArray("artists").mapObjects { json ->
            val browseId = json.optString("browseId").trim()
            val name = json.optString("name").trim()
            if (browseId.isEmpty() || name.isEmpty()) return@mapObjects null
            LibraryArtistEntity(
                browseId = browseId,
                name = name,
                subtitle = json.optString("subtitle"),
                thumbnailUrl = json.optString("thumbnailUrl"),
                addedAt = json.optLong("addedAt", 0L)
            )
        }
        val pins = decodePins(root)

        return BackupSnapshot(
            favorites = favorites,
            history = history,
            stats = stats,
            hidden = hidden,
            playlists = playlists,
            albums = albums,
            artists = artists,
            pins = pins
        )
    }

    /** Unknown kinds and empty targets are skipped, so a newer file still opens. */
    private fun decodePins(root: JSONObject): List<BackupPin> =
        root.optJSONArray("pins").mapObjects { json ->
            val kind = LibraryPins.kindOrNull(json.optString("kind").trim())
                ?: return@mapObjects null
            val target = json.optString("target").trim()
            if (target.isEmpty()) return@mapObjects null
            BackupPin(
                kind = kind,
                target = target,
                pinnedAt = json.optLong("pinnedAt", 0L)
            )
        }

    private fun encodeStat(stat: SongStatsEntity): JSONObject =
        SongJson.toJson(stat.toSong()).apply {
            put("playCount", stat.playCount)
            put("totalPlayedMs", stat.totalPlayedMs)
            put("completedCount", stat.completedCount)
            put("skipCount", stat.skipCount)
            put("firstPlayedAt", stat.firstPlayedAt)
            put("lastPlayedAt", stat.lastPlayedAt)
            put("lastSource", stat.lastSource ?: JSONObject.NULL)
            put("explicitPlayCount", stat.explicitPlayCount)
            put("radioPlayCount", stat.radioPlayCount)
        }

    /** Drops malformed rows instead of failing the whole file. */
    private fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T?): List<T> {
        if (this == null) return emptyList()
        val result = ArrayList<T>(length())
        for (index in 0 until length()) {
            val value = optJSONObject(index)?.let(transform) ?: continue
            result.add(value)
        }
        return result
    }
}
