package me.yoganata.zyn.data.local

import android.content.Context
import me.yoganata.zyn.data.model.PersonalRow
import me.yoganata.zyn.data.model.Song
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/**
 * Personal recommendation row cache so Home is populated immediately on launch.
 * It is separate from [HomeFeedCache] so generic chip/feed changes do not erase
 * personalization results.
 *
 * @property signalPlays Total play count when the cache was created; used to
 * estimate when recommendations should be recomputed.
 */
data class CachedPersonalHome(
    val rows: List<PersonalRow>,
    val savedAt: Long,
    val signalPlays: Int
) {
    /** True when the cache age is below [maxAgeMs] and the signal has not changed much. */
    fun isFresh(maxAgeMs: Long, currentPlays: Int): Boolean {
        if (savedAt <= 0L || rows.isEmpty()) return false
        if (System.currentTimeMillis() - savedAt > maxAgeMs) return false
        return abs(currentPlays - signalPlays) < SIGNAL_PLAYS_TOLERANCE
    }

    companion object {
        const val SIGNAL_PLAYS_TOLERANCE = 3
    }
}

/** Personal recommendation row storage in `SharedPreferences`. */
class PersonalHomeCache(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): CachedPersonalHome? = runCatching {
        prefs.getString(KEY_PERSONAL, null)?.let { decode(it) }
    }.getOrNull()

    fun save(cached: CachedPersonalHome) {
        if (cached.rows.isEmpty()) return
        runCatching {
            prefs.edit().putString(KEY_PERSONAL, encode(cached)).apply()
        }
    }

    fun clear() {
        runCatching { prefs.edit().remove(KEY_PERSONAL).apply() }
    }

    private fun encode(cached: CachedPersonalHome): String = JSONObject().apply {
        put("version", VERSION)
        put(
            "rows",
            JSONArray().apply {
                cached.rows.forEach { row ->
                    put(
                        JSONObject().apply {
                            put("id", row.id)
                            row.artist?.let { put("artist", it) }
                            row.genre?.let { put("genre", it) }
                            put("songs", SongJson.toJsonArray(row.songs))
                        }
                    )
                }
            }
        )
        put("savedAt", cached.savedAt)
        put("signalPlays", cached.signalPlays)
    }.toString()

    private fun decode(payload: String): CachedPersonalHome? = runCatching {
        val json = JSONObject(payload)
        if (json.optInt("version", 0) != VERSION) return null
        val rows = mutableListOf<PersonalRow>()
        val array = json.optJSONArray("rows") ?: JSONArray()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
            val songs = SongJson.listFromJson(item.optJSONArray("songs"))
            if (songs.isEmpty()) continue
            rows += PersonalRow(
                id = id,
                artist = item.optString("artist").takeIf { it.isNotBlank() },
                genre = item.optString("genre").takeIf { it.isNotBlank() },
                songs = songs
            )
        }
        if (rows.isEmpty()) return null
        CachedPersonalHome(
            rows = rows,
            savedAt = json.optLong("savedAt", 0L),
            signalPlays = json.optInt("signalPlays", 0)
        )
    }.getOrNull()

    private companion object {
        const val PREFS_NAME = "zyn_personal_cache"
        const val KEY_PERSONAL = "personal_v1"

        /**
         * Version 2 stores the genre id for "Mix <genre>" rows. Version 1
         * caches were built by the pre-history seed rule and are discarded so
         * an update does not keep stale rows for a whole cache window.
         */
        const val VERSION = 2
    }
}
