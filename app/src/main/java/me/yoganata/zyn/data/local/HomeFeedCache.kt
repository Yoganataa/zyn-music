package me.yoganata.zyn.data.local

import android.content.Context
import me.yoganata.zyn.data.model.HomeChip
import me.yoganata.zyn.data.model.Song
import org.json.JSONArray
import org.json.JSONObject

/** Home cache contents: quick picks, chips, and the last chip feed. */
data class CachedHome(
    val songs: List<Song>,
    val chips: List<HomeChip>,
    val selectedChipId: String?,
    val chipSongs: List<Song>,
    val savedAt: Long,
    val contentLocale: String? = null
) {
    /** True when the cache is fresh enough to use without a network refresh. */
    fun isFresh(maxAgeMs: Long): Boolean =
        savedAt > 0L && System.currentTimeMillis() - savedAt <= maxAgeMs
}

/**
 * Home cache so the app is populated immediately on launch and then refreshed
 * in the background by a network request.
 *
 * Version 3 stores YouTube's own chips (labels and browse params), the app
 * language and region that produced them, and the last chip feed. Version 2
 * cached app-mapped chips, so it is discarded to avoid showing stale
 * country-specific moods. Old data (the `songs` key) is still read as a
 * fallback so existing installs do not lose Home entirely.
 */
class HomeFeedCache(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): CachedHome? = runCatching {
        val payload = prefs.getString(KEY_HOME_V2, null)
        if (payload != null) {
            decode(payload)
        } else {
            val legacy = prefs.getString(KEY_LEGACY_SONGS, null) ?: return null
            CachedHome(
                songs = SongJson.listFromJson(JSONArray(legacy)),
                chips = emptyList(),
                selectedChipId = null,
                chipSongs = emptyList(),
                savedAt = 0L
            )
        }
    }.getOrNull()

    fun save(cached: CachedHome) {
        if (cached.songs.isEmpty() && cached.chipSongs.isEmpty()) return
        // A chip-only response must not erase songs that are still good.
        val merged = if (cached.songs.isEmpty()) {
            load()?.let { cached.copy(songs = it.songs, chips = cached.chips.ifEmpty { it.chips }) }
                ?: cached
        } else {
            cached
        }
        runCatching {
            prefs.edit().putString(KEY_HOME_V2, encode(merged)).apply()
        }
    }

    fun clear() {
        runCatching { prefs.edit().remove(KEY_HOME_V2).apply() }
    }

    private fun encode(cached: CachedHome): String = JSONObject().apply {
        put("version", VERSION)
        put("songs", SongJson.toJsonArray(cached.songs))
        put(
            "chips",
            JSONArray().apply {
                cached.chips.forEach { chip ->
                    put(
                        JSONObject().apply {
                            put("id", chip.id)
                            put("label", chip.label)
                            chip.browseId?.let { put("browseId", it) }
                            chip.params?.let { put("params", it) }
                            chip.query?.let { put("query", it) }
                        }
                    )
                }
            }
        )
        cached.selectedChipId?.let { put("selectedChipId", it) }
        cached.contentLocale?.let { put("contentLocale", it) }
        put("chipSongs", SongJson.toJsonArray(cached.chipSongs))
        put("savedAt", cached.savedAt)
    }.toString()

    private fun decode(payload: String): CachedHome? = runCatching {
        val json = JSONObject(payload)
        if (json.optInt("version", 0) != VERSION) return null
        val songs = SongJson.listFromJson(json.optJSONArray("songs"))
        val chips = mutableListOf<HomeChip>()
        val chipArray = json.optJSONArray("chips")
        if (chipArray != null) {
            for (index in 0 until chipArray.length()) {
                val chip = chipArray.optJSONObject(index) ?: continue
                val id = chip.optString("id").takeIf { it.isNotBlank() } ?: continue
                val label = chip.optString("label").takeIf { it.isNotBlank() } ?: continue
                chips += HomeChip(
                    id = id,
                    label = label,
                    browseId = chip.optString("browseId").takeIf { it.isNotBlank() },
                    params = chip.optString("params").takeIf { it.isNotBlank() },
                    query = chip.optString("query").takeIf { it.isNotBlank() }
                )
            }
        }
        CachedHome(
            songs = songs,
            chips = chips,
            selectedChipId = json.optString("selectedChipId").takeIf { it.isNotBlank() },
            chipSongs = SongJson.listFromJson(json.optJSONArray("chipSongs")),
            savedAt = json.optLong("savedAt", 0L),
            contentLocale = json.optString("contentLocale").takeIf { it.isNotBlank() }
        )
    }.getOrNull()

    private companion object {
        const val PREFS_NAME = "zyn_home_cache"
        const val KEY_HOME_V2 = "home_v2"
        const val KEY_LEGACY_SONGS = "songs"
        const val VERSION = 3
    }
}
