package me.yoganata.zyn.data.local

import me.yoganata.zyn.data.model.Song
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serializes [Song] to/from JSON for the Home cache and queue snapshots.
 * Uses Android's built-in `org.json` to avoid adding a dependency.
 */
internal object SongJson {

    fun toJson(song: Song): JSONObject = JSONObject().apply {
        put("videoId", song.videoId)
        put("title", song.title)
        put("artist", song.artist)
        put("thumbnailUrl", song.thumbnailUrl)
        put("durationSec", song.durationSec)
        if (song.isExplicit) put("isExplicit", true)
        if (!song.localUri.isNullOrBlank()) put("localUri", song.localUri)
        if (!song.creditsBrowseId.isNullOrBlank()) put("creditsBrowseId", song.creditsBrowseId)
    }

    fun fromJson(json: JSONObject): Song? {
        val videoId = json.optString("videoId").trim()
        val title = json.optString("title").trim()
        if (videoId.isEmpty() || title.isEmpty()) return null
        return Song(
            videoId = videoId,
            title = title,
            artist = json.optString("artist"),
            thumbnailUrl = json.optString("thumbnailUrl"),
            durationSec = json.optLong("durationSec", 0L).coerceAtLeast(0L),
            creditsBrowseId = json.optString("creditsBrowseId").trim().ifBlank { null },
            isExplicit = json.optBoolean("isExplicit", false),
            localUri = json.optString("localUri").trim().ifBlank { null }
        )
    }

    fun toJsonArray(songs: List<Song>): JSONArray = JSONArray().apply {
        songs.forEach { put(toJson(it)) }
    }

    fun listFromJson(array: JSONArray?): List<Song> {
        if (array == null) return emptyList()
        val songs = ArrayList<Song>(array.length())
        for (index in 0 until array.length()) {
            val song = array.optJSONObject(index)?.let { fromJson(it) } ?: continue
            songs.add(song)
        }
        return songs
    }
}
